package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository

data class AnalyticsUiState(
    val temperaturePoints: List<ChartPoint> = emptyList(),
    val humidityPoints: List<ChartPoint> = emptyList(),
    val liveTemperature: Double? = null,
    val liveHumidity: Double? = null,
    val liveSocketState: Boolean? = null,
    val isLoading: Boolean = false,
    val selectedPeriod: String = "D",
    val error: String? = null
)

data class ChartPoint(
    val xLabel: String,
    val value: Double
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
                    .map { ChartPoint(formatLabel(it.time, period), it.value) }

                val humPoints = history
                    .filter { it.type.equals("HUMIDITY", ignoreCase = true) }
                    .map { ChartPoint(formatLabel(it.time, period), it.value) }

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

    private fun observeLiveUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry().collect { data ->
                if (data.macAddress.equals(macAddress, ignoreCase = true)) {
                    val newSocketState = when {
                        data.socketState != null -> data.socketState
                        data.state != null -> data.state.uppercase() == "ON"
                        else -> null
                    }

                    println("📱 [ViewModel] Оновлення стану розетки: $newSocketState (отримано socketState=${data.socketState}, state=${data.state})")

                    _uiState.update { current ->
                        current.copy(
                            liveTemperature = data.temperature,
                            liveHumidity = data.humidity,
                            liveSocketState = newSocketState
                        )
                    }
                }
            }
        }
    }

    private fun formatLabel(time: String, period: String): String {
        return try {
            if (period == "D") time.substringAfter("T").take(5)
            else time.substringBefore("T").split("-").let { "${it[2]}.${it[1]}" }
        } catch (e: Exception) {
            time.take(5)
        }
    }

    fun toggleSocket(currentState: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val newPayload = if (currentState) "OFF" else "ON"
            val success = repository.sendCommand(deviceId, "TOGGLE", newPayload)

            if (success) {
                _uiState.update { it.copy(liveSocketState = !currentState) }
            } else {
                _uiState.update { it.copy(error = "Не вдалося відправити команду") }
            }
        }
    }

    fun scheduleTimer(deviceId: Int, action: String, timeStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val parts = timeStr.split(":").mapNotNull { it.toIntOrNull() }
            if (parts.size != 2) {
                _uiState.update { it.copy(error = "Невірний формат часу (HH:mm)") }
                return@launch
            }

            val hour = parts[0]
            val minute = parts[1]

            val success = repository.sendCommand(
                deviceId = deviceId,
                command = "SCHEDULE",
                payload = "$action|$hour:$minute"
            )

            if (success) {
                println("✅ Таймер заплановано: $action о $hour:$minute")
                _uiState.update { it.copy(error = null) }
            } else {
                _uiState.update { it.copy(error = "Не вдалося запланувати таймер") }
            }
        }
    }
}