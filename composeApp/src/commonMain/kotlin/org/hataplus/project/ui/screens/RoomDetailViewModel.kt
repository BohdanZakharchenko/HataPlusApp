package org.hataplus.project.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.DeviceWithTelemetry
import java.util.ArrayList

class RoomDetailViewModel(
    private val repository: TelemetryRepository,
    private val roomId: Int
) : ViewModel() {

    private val _devices = MutableStateFlow<List<DeviceWithTelemetry>>(emptyList())
    val uiState: StateFlow<List<DeviceWithTelemetry>> = _devices.asStateFlow()

    init {
        println("🚀 [RoomDetailViewModel] Ініціалізація для кімнати $roomId")
        refreshData()
    }

    // Метод для примусового або повторного оновлення даних (можна викликати при OnResume)
    fun refreshData() {
        loadDevices()
        observeTelemetryUpdates()
    }

    private fun loadDevices() {
        viewModelScope.launch {
            try {
                val devicesFromDb = repository.getDevicesByRoom(roomId)
                println("📊 [RoomDetail] Завантажено ${devicesFromDb.size} пристроїв з БД")
                _devices.value = devicesFromDb
            } catch (e: Exception) {
                println("❌ [RoomDetail] Помилка завантаження бази даних: ${e.message}")
            }
        }
    }

    private fun observeTelemetryUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry()
                .filterNotNull() // Ігноруємо null-кадри відразу
                .collect { liveData ->
                    println("📱 [RoomDetail] WebSocket: MAC=${liveData.macAddress} | state='${liveData.state}' | temp=${liveData.temperature} | socketState=${liveData.socketState}")

                    _devices.update { currentList ->
                        val updatedList = currentList.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {

                                // Якщо state прийшов пустим, зберігаємо той статус, який уже був у пристрою в БД/пам'яті
                                val newStatus = when {
                                    liveData.state?.lowercase() == "offline" -> "offline"
                                    liveData.state?.lowercase() == "online" -> "online"
                                    else -> device.status
                                }

                                println("✨ [RoomDetail] Оновлюємо стан пристрою ${device.name} (Статус: $newStatus)")

                                device.copy(
                                    status = newStatus,
                                    // Оновлюємо дані тільки якщо вони явно присутні в поточному пакеті WebSocket
                                    lastTemperature = liveData.temperature ?: device.lastTemperature,
                                    lastHumidity = liveData.humidity ?: device.lastHumidity,
                                    // Важливо: перевіряємо чи прийшов новий стан розетки, щоб не підміняти його старим
                                    socketState = liveData.socketState ?: device.socketState
                                )
                            } else {
                                device
                            }
                        }
                        ArrayList(updatedList)
                    }
                }
        }
    }
}