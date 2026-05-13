package org.hataplus.project.data

import io.ktor.client.call.*
import io.ktor.client.plugins.websocket.*
import io.ktor.http.*
import io.ktor.websocket.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json
import org.hataplus.project.AppConfig
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.domain.TelemetryData
import org.hataplus.project.models.RoomDto
import org.hataplus.project.models.DeviceWithTelemetry
import org.hataplus.project.models.EspDeviceData

class TelemetryRepositoryImpl(private val apiClient: ApiClient) : TelemetryRepository {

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
        apiClient.getDevices(roomId) ?: emptyList()
    } catch (e: Exception) {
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
    override fun observeTelemetry(): Flow<EspDeviceData> = flow {
        println("🚀 DEBUG: observeTelemetry() ВИКЛИКАНО")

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
                            try {
                                val data = Json.decodeFromString<EspDeviceData>(text)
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
    }.flowOn(Dispatchers.IO)

    // ==================== ІСТОРІЯ ДЛЯ АНАЛІТИКИ ====================
    override suspend fun getDeviceHistory(macAddress: String, period: String): List<EspDeviceData> {
        return try {
            apiClient.getDeviceHistory(macAddress, period)
        } catch (e: Exception) {
            println("Помилка завантаження історії для $macAddress: ${e.message}")
            emptyList()
        }
    }
}