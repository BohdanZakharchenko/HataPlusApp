package org.hataplus.project.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.DeviceWithTelemetry

class RoomDetailViewModel(
    private val repository: TelemetryRepository,
    private val roomId: Int
) : ViewModel() {

    // Головне джерело істини для UI
    private val _devices = MutableStateFlow<List<DeviceWithTelemetry>>(emptyList())
    val uiState: StateFlow<List<DeviceWithTelemetry>> = _devices.asStateFlow()

    init {
        println("🚀 DEBUG: ViewModel Init для кімнати $roomId")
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
                        println("📥 WebSocket: отримано null")
                        return@collect
                    }

                    println("📱 Додаток отримав дані: MAC=${liveData.macAddress}, T=${liveData.temperature}")

                    _devices.update { currentList ->
                        val updated = currentList.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {
                                println("✨ Оновлюємо UI для пристрою ${device.name}")
                                device.copy(
                                    lastTemperature = liveData.temperature,
                                    lastHumidity = liveData.humidity,
                                    status = "online"
                                )
                            } else device
                        }
                        updated
                    }
                }
        }
    }
}