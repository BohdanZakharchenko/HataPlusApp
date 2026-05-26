package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.*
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
    val value: Double,
    val timestamp: Instant? = null   // Для фільтрації по даті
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

    private fun observeLiveUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry().collect { data ->
                if (data.macAddress.equals(macAddress, ignoreCase = true)) {
                    val newSocketState = when {
                        data.socketState != null -> data.socketState
                        data.state != null -> data.state.equals("ON", ignoreCase = true)
                        else -> null
                    }

                    println("📱 [ViewModel] Оновлення стану розетки для $macAddress → $newSocketState")

                    _uiState.update {
                        it.copy(
                            liveTemperature = data.temperature,
                            liveHumidity = data.humidity,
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
                if (period == "D") {
                    timeStr.substringAfter("T").take(5) // HH:mm
                } else {
                    val date = timeStr.substringBefore("T").split("-")
                    "${date[2]}.${date[1]}" // DD.MM
                }
            } else {
                timeStr.take(5)
            }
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

            println("🔄 Відправляємо команду: $newPayload")

            val success = repository.sendCommand(deviceId, "TOGGLE", newPayload)

            if (!success) {
                _uiState.update { it.copy(error = "Не вдалося відправити команду") }
            }
            // НЕ інвертуємо локально! Чекаємо відповіді від пристрою через WebSocket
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
            } else {
                _uiState.update { it.copy(error = "Не вдалося запланувати таймер") }
            }
        }
    }
}