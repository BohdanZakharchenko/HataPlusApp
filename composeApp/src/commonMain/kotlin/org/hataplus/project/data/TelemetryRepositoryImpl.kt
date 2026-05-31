package org.hataplus.project.data

import io.ktor.client.call.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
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
import org.hataplus.project.models.*


class TelemetryRepositoryImpl(private val apiClient: ApiClient) : TelemetryRepository {

    private val deviceStatusCache = LinkedHashMap<String, String>()
    private val cacheMutex = Mutex()

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    // ==================== ОСНОВНІ МЕТОДИ ====================
    override suspend fun getTelemetry(device: String): List<TelemetryData> = try {
        apiClient.getTelemetry(device) ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    override suspend fun getRooms(): List<RoomDto> = try {
        apiClient.getRooms() ?: emptyList()
    } catch (e: Exception) { emptyList() }

    override suspend fun getDevicesByRoom(roomId: Int): List<DeviceWithTelemetry> = try {
        val devicesFromServer = apiClient.getDevices(roomId) ?: emptyList()
        devicesFromServer.map { device ->
            val lookupKey = device.macAddress.trim().lowercase()
            val cachedStatus = cacheMutex.withLock { deviceStatusCache[lookupKey] }
            if (cachedStatus != null) device.copy(status = cachedStatus) else device
        }
    } catch (e: Exception) { emptyList() }

    override suspend fun createRoom(room: RoomDto): RoomDto? = try {
        apiClient.createRoom(room)
    } catch (e: Exception) { null }

    override suspend fun createDevice(
        roomId: Int,
        name: String,
        type: String,
        macAddress: String
    ): DeviceWithTelemetry? = try {
        apiClient.createDevice(roomId, name, type, macAddress)
    } catch (e: Exception) { null }

    override suspend fun getDiscoveredDevices(type: String): List<String> = try {
        apiClient.getDiscoveredDevices(type) ?: emptyList()
    } catch (e: Exception) { emptyList() }

    override fun observeTelemetry(): Flow<EspDeviceData> = SharedTelemetryFlow

    override suspend fun getDeviceHistory(macAddress: String, period: String): List<TelemetryResponse> {
        return try {
            val url = "${AppConfig.httpUrl}/devices/$macAddress/history"
            apiClient.httpClient.get(url) {
                parameter("period", period)
            }.body()
        } catch (e: Exception) {
            emptyList()
        }
    }

    override suspend fun sendCommand(deviceId: Int, command: String, payload: String): Boolean {
        val request = DeviceCommandRequest(deviceId, command, payload)
        return apiClient.sendDeviceCommand(request)
    }

    // ==================== ТАЙМЕРИ ====================
    override suspend fun getScheduledActions(deviceId: Int): List<ScheduledActionResponse> {
        return try {
            apiClient.httpClient.get("${AppConfig.httpUrl}/devices/$deviceId/schedules")
                .body()
        } catch (e: Exception) {
            println("❌ Помилка отримання таймерів: ${e.message}")
            emptyList()
        }
    }

    override suspend fun deleteScheduledAction(scheduleId: Int): Boolean {
        return try {
            val response = apiClient.httpClient.delete("${AppConfig.httpUrl}/devices/schedules/$scheduleId")
            response.status.value == 200
        } catch (e: Exception) {
            println("❌ Помилка видалення таймера: ${e.message}")
            false
        }
    }

//    override suspend fun login(email: String, password: String): Boolean {
//        val response = apiClient.login(AuthRequest(email, password))
//        return if (response != null) {
//            SessionManager.token = response.token
//            SessionManager.role = response.role
//            SessionManager.userId = response.userId
//            true
//        } else {
//            false
//        }
//    }

    // === РЕАЛІЗАЦІЯ МЕТОДІВ АВТОРЫЗАЦІЇ ===

    override suspend fun login(email: String, password: String): Boolean {
        // Упаковуємо в AuthRequest і робимо запит до API
        val response = apiClient.login(org.hataplus.project.models.AuthRequest(email, password))
        return if (response != null) {
            // Зберігаємо токен та роль у наш KMP SessionManager
            org.hataplus.project.data.SessionManager.token = response.token
            org.hataplus.project.data.SessionManager.role = response.role
            org.hataplus.project.data.SessionManager.userId = response.userId
            true
        } else {
            false
        }
    }

    override suspend fun registerGuest(email: String, password: String, phoneNum: String): Boolean {
        // Упаковуємо в RegisterGuestRequest для сервера
        return apiClient.registerGuest(org.hataplus.project.models.RegisterGuestRequest(email, password, phoneNum))
    }

    // ==================== WEBSOCKET ====================
    private val repositoryScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    private val SharedTelemetryFlow: SharedFlow<EspDeviceData> = flow {
        while (true) {
            try {
                apiClient.httpClient.wss(
                    method = HttpMethod.Get,
                    host = AppConfig.baseUrl,
                    path = "/ws/devices"
                ) {
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val text = frame.readText()
                            try {
                                val data = lenientJson.decodeFromString<EspDeviceData>(text)
                                val macKey = data.macAddress.trim().lowercase()
                                val stateValue = data.state?.trim()?.lowercase()

                                if (!stateValue.isNullOrBlank()) {
                                    cacheMutex.withLock {
                                        deviceStatusCache[macKey] = stateValue
                                    }
                                } else {
                                    cacheMutex.withLock {
                                        deviceStatusCache[macKey] = "online"
                                    }
                                }
                                emit(data)
                            } catch (e: Exception) {}
                        }
                    }
                }
            } catch (e: Exception) {
                delay(5000)
            }
        }
    }.shareIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        replay = 1
    )
}