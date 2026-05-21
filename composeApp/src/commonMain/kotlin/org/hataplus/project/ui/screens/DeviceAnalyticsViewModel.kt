package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

data class AnalyticsUiState(
    val temperaturePoints: List<ChartPoint> = emptyList(),
    val humidityPoints: List<ChartPoint> = emptyList(),
    val isLoading: Boolean = false,
    val selectedPeriod: String = "D",
    val error: String? = null
)

data class ChartPoint(
    val xLabel: String,
    val value: Double,
    val timestamp: Long // Використовуємо стабільний Long для сортування точок
)

class DeviceAnalyticsViewModel(
    private val macAddress: String,
    private val repository: org.hataplus.project.domain.TelemetryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        loadHistory("D")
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
                    .filter { it.type.equals("temperature", ignoreCase = true) }
                    .map {
                        ChartPoint(
                            xLabel = formatLabel(it.time, period),
                            value = it.value,
                            timestamp = parseTimestamp(it.time)
                        )
                    }
                    .sortedBy { it.timestamp }

                val humPoints = history
                    .filter { it.type.equals("humidity", ignoreCase = true) }
                    .map {
                        ChartPoint(
                            xLabel = formatLabel(it.time, period),
                            value = it.value,
                            timestamp = parseTimestamp(it.time)
                        )
                    }
                    .sortedBy { it.timestamp }

                _uiState.update {
                    it.copy(
                        temperaturePoints = tempPoints,
                        humidityPoints = humPoints,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Unknown error") }
            }
        }
    }

    // Чистий парсинг у Long мілісекунд, стійкий до будь-яких багів бібліотек часу
    private fun parseTimestamp(timeStr: String): Long {
        return try {
            kotlinx.datetime.Instant.parse(timeStr).toEpochMilliseconds()
        } catch (e: Throwable) {
            // Безпечний фолбек: поточний монотонний таймстамп стандартної бібліотеки Kotlin
            kotlin.time.TimeSource.Monotonic.markNow().elapsedNow().inWholeMilliseconds
        }
    }

    // Автономне форматування: працює як через kotlinx.datetime, так і через чисту обробку рядків
    private fun formatLabel(timeStr: String, period: String): String {
        return try {
            val instant = kotlinx.datetime.Instant.parse(timeStr)
            val localDateTime = instant.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())

            if (period == "D") {
                "${localDateTime.hour.toString().padStart(2, '0')}:" +
                        localDateTime.minute.toString().padStart(2, '0')
            } else {
                "${localDateTime.dayOfMonth.toString().padStart(2, '0')}." +
                        localDateTime.monthNumber.toString().padStart(2, '0')
            }
        } catch (e: Throwable) {
            // Надійний текстовий парсер ISO рядків (наприклад, "2026-05-21T22:15:00Z") на випадок збою KMP імпортів
            try {
                if (timeStr.contains("T")) {
                    val datePart = timeStr.substringBefore("T") // "2026-05-21"
                    val timePart = timeStr.substringAfter("T")  // "22:15:00Z"

                    if (period == "D") {
                        timePart.take(5) // Поверне "22:15"
                    } else {
                        val parts = datePart.split("-")
                        if (parts.size == 3) "${parts[2]}.${parts[1]}" else datePart // Поверне "21.05"
                    }
                } else {
                    timeStr.take(5)
                }
            } catch (ex: Exception) {
                timeStr.take(5)
            }
        }
    }
}