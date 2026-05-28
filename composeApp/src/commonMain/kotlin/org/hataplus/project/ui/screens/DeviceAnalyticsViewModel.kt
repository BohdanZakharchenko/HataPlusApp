package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.ScheduledActionResponse


data class AnalyticsUiState(
    val temperaturePoints: List<ChartPoint> = emptyList(),
    val humidityPoints: List<ChartPoint> = emptyList(),
    val liveTemperature: Double? = null,
    val liveHumidity: Double? = null,
    val liveSocketState: Boolean? = null,
    val scheduledActions: List<ScheduledActionResponse> = emptyList(),
    val isLoading: Boolean = false,
    val selectedPeriod: String = "D",
    val error: String? = null
)

data class ChartPoint(
    val xLabel: String,
    val value: Double,
    val timestamp: Instant? = null
)

class DeviceAnalyticsViewModel(
    private val macAddress: String,
    private val deviceId: Int,
    private val repository: TelemetryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        loadHistory("D")
        loadScheduledActions()
        observeLiveUpdates()
    }

    fun changePeriod(period: String) {
        _uiState.update { it.copy(selectedPeriod = period) }
        loadHistory(period)
    }

    private fun loadHistory(period: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val history = repository.getDeviceHistory(macAddress, period)

                val tempPoints = history
                    .filter { it.type.equals("TEMPERATURE", ignoreCase = true) }
                    .map {
                        ChartPoint(
                            xLabel = formatLabel(it.time, period),
                            value = it.value,
                            timestamp = parseTimestamp(it.time)
                        )
                    }

                val humPoints = history
                    .filter { it.type.equals("HUMIDITY", ignoreCase = true) }
                    .map {
                        ChartPoint(
                            xLabel = formatLabel(it.time, period),
                            value = it.value,
                            timestamp = parseTimestamp(it.time)
                        )
                    }

                _uiState.update {
                    it.copy(
                        temperaturePoints = tempPoints,
                        humidityPoints = humPoints,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    private fun loadScheduledActions() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val actions = repository.getScheduledActions(deviceId)
                _uiState.update { it.copy(scheduledActions = actions) }
                println("✅ Завантажено ${actions.size} запланованих дій для deviceId=$deviceId")
            } catch (e: Exception) {
                println("❌ Помилка завантаження таймерів: ${e.message}")
            }
        }
    }

    fun deleteSchedule(scheduleId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = repository.deleteScheduledAction(scheduleId)
            if (success) {
                loadScheduledActions() // оновлюємо список з сервера
            } else {
                _uiState.update { it.copy(error = "Не вдалося видалити таймер") }
            }
        }
    }

    private fun observeLiveUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry().collect { data ->
                if (data.macAddress.equals(macAddress, ignoreCase = true)) {
                    val newSocketState = when {
                        data.socketState != null -> data.socketState
                        data.state != null -> data.state.equals("ON", ignoreCase = true)
                        else -> null
                    }

                    _uiState.update {
                        it.copy(
                            liveTemperature = data.temperature.takeIf { it > 0 },
                            liveHumidity = data.humidity.takeIf { it > 0 },
                            liveSocketState = newSocketState
                        )
                    }
                }
            }
        }
    }

    private fun formatLabel(timeStr: String, period: String): String {
        return try {
            if (timeStr.contains("T")) {
                if (period == "D") timeStr.substringAfter("T").take(5)
                else {
                    val date = timeStr.substringBefore("T").split("-")
                    "${date[2]}.${date[1]}"
                }
            } else timeStr.take(5)
        } catch (e: Exception) {
            timeStr.take(5)
        }
    }

    private fun parseTimestamp(timeStr: String): Instant? {
        return try {
            Instant.parse(timeStr)
        } catch (e: Exception) {
            null
        }
    }

    fun toggleSocket(currentState: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val newPayload = if (currentState) "OFF" else "ON"
            repository.sendCommand(deviceId, "TOGGLE", newPayload)
        }
    }

    fun scheduleTimer(action: String, timeStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = repository.sendCommand(
                deviceId = deviceId,
                command = "SCHEDULE",
                payload = "$action|$timeStr"
            )

            if (success) {
                println("✅ Таймер $action на $timeStr відправлено")
                loadScheduledActions() // ← Оновлюємо список після створення
            } else {
                _uiState.update { it.copy(error = "Не вдалося запланувати таймер") }
            }
        }
    }
}