package org.hataplus.project.domain

import kotlinx.coroutines.flow.Flow
import org.hataplus.project.models.*


interface TelemetryRepository {

    suspend fun getRooms(): List<RoomDto>
    suspend fun getDevicesByRoom(roomId: Int): List<DeviceWithTelemetry>
    suspend fun createRoom(room: RoomDto): RoomDto?
    suspend fun createDevice(roomId: Int, name: String, type: String, macAddress: String): DeviceWithTelemetry?
    suspend fun getDiscoveredDevices(type: String): List<String>

    fun observeTelemetry(): Flow<EspDeviceData>

    suspend fun getDeviceHistory(macAddress: String, period: String): List<TelemetryResponse>

    suspend fun sendCommand(deviceId: Int, command: String, payload: String): Boolean

    // === ТАЙМЕРИ ===
    suspend fun getScheduledActions(deviceId: Int): List<ScheduledActionResponse>
    suspend fun deleteScheduledAction(scheduleId: Int): Boolean

    suspend fun getTelemetry(device: String): List<TelemetryData>
}