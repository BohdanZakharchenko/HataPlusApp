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

                    println("📱 Оновлення для MAC=${liveData.macAddress}, socketState=${liveData.socketState}")

                    _devices.update { currentList ->
                        currentList.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {
                                println("✨ Оновлюємо UI: ${device.name} → socketState=${liveData.socketState}")

                                device.copy(
                                    lastTemperature = liveData.temperature,
                                    lastHumidity = liveData.humidity,
                                    status = "online",
                                    socketState = liveData.socketState ?: device.socketState  // ← Важливо!
                                )
                            } else device
                        }
                    }
                }
        }
    }
}