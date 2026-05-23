package org.hataplus.project.domain


import kotlinx.coroutines.flow.Flow
import org.hataplus.project.models.*

interface TelemetryRepository {
    suspend fun getTelemetry(device: String): List<TelemetryData> // Твій існуючий метод

    // Додай ці два методи:
    suspend fun getRooms(): List<RoomDto>
    suspend fun getDevicesByRoom(roomId: Int): List<DeviceWithTelemetry>
    suspend fun createRoom(room: RoomDto): RoomDto?
    // У інтерфейсі та реалізації
    suspend fun createDevice(roomId: Int, name: String, type: String, macAddress: String): DeviceWithTelemetry?
    suspend fun getDiscoveredDevices(type: String): List<String>

    fun observeTelemetry(): Flow<EspDeviceData>

    suspend fun getDeviceHistory(macAddress: String, period: String): List<TelemetryResponse>

    suspend fun sendCommand(deviceId: Int, command: String, payload: String): Boolean
}