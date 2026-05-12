package org.hataplus.project.domain

import org.hataplus.project.models.DeviceWithTelemetry
import org.hataplus.project.models.RoomDto
import org.hataplus.project.domain.TelemetryRepository

class HomeFacade(private val repository: TelemetryRepository) {

    // 1. НОВИЙ МЕТОД: Отримати список знайдених ESP32 в мережі
    // Це виправить помилку "No value passed for parameter 'onRefreshDiscovered'"
    suspend fun getDiscoveredDevices(type: String): List<String> {
        return repository.getDiscoveredDevices(type)
    }

    suspend fun getAllRooms(): List<RoomDto> {
        return repository.getRooms()
    }

    suspend fun getDevicesInRoom(roomId: Int): List<DeviceWithTelemetry> {
        val devices = repository.getDevicesByRoom(roomId)

        return devices.map { device ->
            // Виправлено: перевірка типу має відповідати тому, що приходить з сервера (напр. "Temperature")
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
    fun observeTelemetry() = repository.observeTelemetry()
}