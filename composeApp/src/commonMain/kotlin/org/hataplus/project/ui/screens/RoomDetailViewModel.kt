package org.hataplus.project.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.DeviceWithTelemetry

class RoomDetailViewModel(
    private val repository: TelemetryRepository,
    private val roomId: Int
) : ViewModel() {

    private val _devices = MutableStateFlow<List<DeviceWithTelemetry>>(emptyList())
    val uiState: StateFlow<List<DeviceWithTelemetry>> = _devices.asStateFlow()

    init {
        println("🚀 DEBUG: RoomDetailViewModel Init для кімнати $roomId")
        loadDevices()
        observeTelemetryUpdates()
    }

    private fun loadDevices() {
        viewModelScope.launch {
            try {
                val devicesFromDb = repository.getDevicesByRoom(roomId)
                println("DEBUG: Завантажено ${devicesFromDb.size} пристроїв з БД")
                _devices.value = devicesFromDb
            } catch (e: Exception) {
                println("❌ Помилка БД: ${e.message}")
            }
        }
    }

    private fun observeTelemetryUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry()
                .collect { liveData ->
                    if (liveData == null) {
                        println("📥 [RoomDetail] WebSocket: null")
                        return@collect
                    }

                    println("📱 [RoomDetail] ОТРИМАНО: MAC=${liveData.macAddress} | state='${liveData.state}' | temp=${liveData.temperature}")

                    _devices.update { currentList ->
                        val updatedList = currentList.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {

                                val newStatus = if (liveData.state?.lowercase() == "offline") {
                                    "offline"
                                } else {
                                    "online"
                                }

                                println("✨ [RoomDetail] Оновлюємо ${device.name} → $newStatus")

                                device.copy(
                                    status = newStatus,
                                    lastTemperature = liveData.temperature ?: device.lastTemperature,
                                    lastHumidity = liveData.humidity ?: device.lastHumidity,
                                    socketState = liveData.socketState ?: device.socketState
                                )
                            } else {
                                device
                            }
                        }
                        // Створюємо новий екземпляр списку, щоб StateFlow зафіксував зміну посилання
                        ArrayList(updatedList)
                    }
                }
        }
    }
}