package org.hataplus.project.data

import io.ktor.client.call.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.*
import io.ktor.websocket.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.hataplus.project.AppConfig
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.domain.TelemetryData
import org.hataplus.project.models.DeviceCommandRequest
import org.hataplus.project.models.RoomDto
import org.hataplus.project.models.DeviceWithTelemetry
import org.hataplus.project.models.EspDeviceData
import org.hataplus.project.models.TelemetryResponse

class TelemetryRepositoryImpl(private val apiClient: ApiClient) : TelemetryRepository {

    // KMP-сумісна колекція для кешу
    private val deviceStatusCache = LinkedHashMap<String, String>()

    // KMP-сумісний м'ютекс для забезпечення безпечного доступу з різних потоків
    private val cacheMutex = Mutex()

    // Гнучкий парсер JSON, який не викидає помилок при відсутніх або додаткових полях
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    override suspend fun getTelemetry(device: String): List<TelemetryData> = try {
        apiClient.getTelemetry(device) ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    override suspend fun getRooms(): List<RoomDto> = try {
        apiClient.getRooms() ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    override suspend fun getDevicesByRoom(roomId: Int): List<DeviceWithTelemetry> = try {
        val devicesFromServer = apiClient.getDevices(roomId) ?: emptyList()

        println("🔍 [Repository] getDevicesByRoom() повернув ${devicesFromServer.size} пристроїв з сервера")

        // Потокобезпечно підміняємо статус пристроїв на актуальний з нашого локального кешу
        devicesFromServer.map { device ->
            val lookupKey = device.macAddress.trim().lowercase()

            // Використовуємо Mutex для безпечного читання з мапи всередині корутини
            val cachedStatus = cacheMutex.withLock {
                deviceStatusCache[lookupKey]
            }

            println("🔍 [Repository] Перевірка кешу для пристрою '${device.name}': Шукаємо ключ='$lookupKey' | Знайдено статусу='$cachedStatus'")

            if (cachedStatus != null) {
                println("🎯 [Repository] УСПІШНА ПІДМІНА СТАТУСУ для ${device.name} -> $cachedStatus")
                device.copy(status = cachedStatus)
            } else {
                device
            }
        }
    } catch (e: Exception) {
        println("❌ Помилка обробки getDevicesByRoom: ${e.message}")
        emptyList()
    }

    override suspend fun createRoom(room: RoomDto): RoomDto? = try {
        apiClient.createRoom(room)
    } catch (e: Exception) {
        println("Network error in createRoom: ${e.message}")
        null
    }

    override suspend fun createDevice(
        roomId: Int,
        name: String,
        type: String,
        macAddress: String
    ): DeviceWithTelemetry? = try {
        apiClient.createDevice(roomId, name, type, macAddress)
    } catch (e: Exception) {
        null
    }

    override suspend fun getDiscoveredDevices(type: String): List<String> = try {
        apiClient.getDiscoveredDevices(type) ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    // ==================== WEBSOCKET ====================
    private val repositoryScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    private val SharedTelemetryFlow: SharedFlow<EspDeviceData> = flow {
        println("🚀 DEBUG: Глобальний observeTelemetry() запущено в репозиторії")
        while (true) {
            try {
                apiClient.httpClient.wss(
                    method = HttpMethod.Get,
                    host = AppConfig.baseUrl,
                    path = "/ws/devices"
                ) {
                    println("✅ WSS З'ЄДНАННЯ ВСТАНОВЛЕНО!")
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val text = frame.readText()
                            println("📡 [Repository] Отримано сирий текст з WS: $text")
                            try {
                                val data = lenientJson.decodeFromString<EspDeviceData>(text)

                                val macKey = data.macAddress.toString().trim().lowercase()
                                val stateValue = data.state?.toString()?.trim()?.lowercase()

                                if (!stateValue.isNullOrBlank()) {
                                    // Потокобезпечно записуємо значення в мапу
                                    cacheMutex.withLock {
                                        deviceStatusCache[macKey] = stateValue
                                    }
                                    println("💾 [Repository] Кешовано статус: $macKey -> $stateValue")
                                } else {
                                    cacheMutex.withLock {
                                        deviceStatusCache[macKey] = "online"
                                    }
                                }

                                emit(data)
                            } catch (e: Exception) {
                                println("❌ Десеріалізація невдала: ${e.message}")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                println("❌ WSS помилка: ${e.message}")
                delay(5000)
            }
        }
    }.shareIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
        replay = 1
    )

    override fun observeTelemetry(): Flow<EspDeviceData> {
        return SharedTelemetryFlow
    }

    // ==================== ІСТОРІЯ ДЛЯ АНАЛІТИКИ ====================
    override suspend fun getDeviceHistory(macAddress: String, period: String): List<TelemetryResponse> {
        return try {
            val url = "${AppConfig.httpUrl}/devices/$macAddress/history"

            println("📡 ЗАПИТ ІСТОРІЇ → $url?period=$period")

            val response = apiClient.httpClient.get(url) {
                parameter("period", period)
            }.body<List<TelemetryResponse>>()

            println("✅ Отримано ${response.size} записів")
            response
        } catch (e: Exception) {
            println("❌ Помилка getDeviceHistory: ${e.message}")
            e.printStackTrace()
            emptyList()
        }
    }

    override suspend fun sendCommand(deviceId: Int, command: String, payload: String): Boolean {
        val request = DeviceCommandRequest(
            deviceId = deviceId,
            command = command,
            payload = payload
        )
        return apiClient.sendDeviceCommand(request)
    }
}