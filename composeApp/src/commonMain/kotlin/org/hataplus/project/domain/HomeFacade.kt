package org.hataplus.project.domain

import kotlinx.coroutines.flow.Flow
import org.hataplus.project.models.DeviceWithTelemetry
import org.hataplus.project.models.RegisterGuestRequest
import org.hataplus.project.models.RoomDto
import org.hataplus.project.models.EspDeviceData

class HomeFacade(private val repository: TelemetryRepository) {

    // 1. Отримати список знайдених ESP32 в мережі
    suspend fun getDiscoveredDevices(type: String): List<String> {
        return repository.getDiscoveredDevices(type)
    }

    suspend fun getAllRooms(): List<RoomDto> {
        return repository.getRooms()
    }

    suspend fun getDevicesInRoom(roomId: Int): List<DeviceWithTelemetry> {
        val devices = repository.getDevicesByRoom(roomId)

        return devices.map { device ->
            if ((device.type == "Temperature" || device.type == "SENSOR") && device.lastTemperature != null) {
                val formattedTemp = TemperatureStrategy().format(device.lastTemperature!!)
                device.copy(lastTemperature = formattedTemp.toDoubleOrNull() ?: device.lastTemperature)
            } else {
                device
            }
        }
    }

    suspend fun getFormattedTelemetry(device: String): Map<String, String> {
        val rawData = repository.getTelemetry(device)
        return rawData.associate { data ->
            val strategy = when (data.type.lowercase()) {
                "temperature" -> TemperatureStrategy()
                else -> DefaultStrategy()
            }
            data.type to strategy.format(data.value)
        }
    }

    suspend fun addRoom(name: String) {
        val newRoom = RoomDto(roomId = 0, homeId = 1, name = name)
        repository.createRoom(newRoom)
    }

    suspend fun addDevice(name: String, type: String, macAddress: String, roomId: Int) {
        repository.createDevice(
            roomId = roomId,
            name = name,
            type = type,
            macAddress = macAddress
        )
    }

    // Виправлено: залишено один єдиний метод спостереження за телеметрією
    fun observeTelemetry(): Flow<EspDeviceData> {
        return repository.observeTelemetry()
    }

    // === МЕТОДИ ДЛЯ АВТОРИЗАЦІЇ ТА РОЛЕЙ (Тепер всередині класу) ===

    suspend fun login(email: String, pass: String): Boolean {
        return repository.login(email, pass)
    }

    suspend fun registerGuest(email: String, pass: String, phone: String): Boolean {
        return repository.registerGuest(RegisterGuestRequest(email, pass, phone, emptyList()))
    }

    suspend fun registerGuest(request: RegisterGuestRequest): Boolean {
        return repository.registerGuest(request)
    }
}
