package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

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
    val timestamp: Long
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

                val rawTemp = history.filter { it.type.equals("temperature", ignoreCase = true) }
                val rawHum = history.filter { it.type.equals("humidity", ignoreCase = true) }

                val tempPoints = when (period) {
                    "D" -> {
                        val lastDate = rawTemp.maxOfOrNull { it.time.substringBefore("T") }
                        rawTemp.filter { it.time.substringBefore("T") == lastDate }
                            .map {
                                ChartPoint(
                                    xLabel = formatLabelWithStrings(it.time, period),
                                    value = it.value,
                                    timestamp = parseStringToFakeLong(it.time)
                                )
                            }.sortedBy { it.timestamp }
                    }
                    "W" -> aggregateWeeklyData(rawTemp)
                    else -> aggregateGenericData(rawTemp, period)
                }

                val humPoints = when (period) {
                    "D" -> {
                        val lastDate = rawHum.maxOfOrNull { it.time.substringBefore("T") }
                        rawHum.filter { it.time.substringBefore("T") == lastDate }
                            .map {
                                ChartPoint(
                                    xLabel = formatLabelWithStrings(it.time, period),
                                    value = it.value,
                                    timestamp = parseStringToFakeLong(it.time)
                                )
                            }.sortedBy { it.timestamp }
                    }
                    "W" -> aggregateWeeklyData(rawHum)
                    else -> aggregateGenericData(rawHum, period)
                }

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

    private fun aggregateWeeklyData(rawTelemetry: List<org.hataplus.project.models.TelemetryResponse>): List<ChartPoint> {
        val daysOfWeekLabels = listOf("Нд", "Пн", "Вв", "Ср", "Чт", "Пт", "Сб")

        // Групуємо записи за чистою датою (наприклад, "2026-05-21")
        val groupedByDate = rawTelemetry.groupBy { it.time.substringBefore("T") }

        // Створюємо структуру для збереження розрахованих днів: DayNumber (1..7 де 1=Пн, 7=Нд) до даних
        val dayPointsMap = mutableMapOf<Int, Pair<String, Double>>()

        groupedByDate.forEach { (dateStr, dayRecords) ->
            if (!dayRecords.isNullOrEmpty()) {
                val averageValue = dayRecords.map { it.value }.average()

                // Вираховуємо день тижня вручну з рядка дати
                val parts = dateStr.split("-")
                if (parts.size == 3) {
                    val year = parts[0].toIntOrNull() ?: 2026
                    val month = parts[1].toIntOrNull() ?: 1
                    val day = parts[2].toIntOrNull() ?: 1

                    // Алгоритм Сакамото для визначення дня тижня (0 = Неділя, 1 = Понеділок...)
                    val t = listOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
                    val adjustedYear = if (month < 3) year - 1 else year
                    val dayOfWeekIdx = (adjustedYear + adjustedYear / 4 - adjustedYear / 100 + adjustedYear / 400 + t[month - 1] + day) % 7

                    val dayLabel = daysOfWeekLabels[dayOfWeekIdx]

                    // Перетворюємо індекс для сортування (щоб Понеділок був 1, а Неділя 7)
                    val sortIndex = if (dayOfWeekIdx == 0) 7 else dayOfWeekIdx

                    dayPointsMap[sortIndex] = Pair(dayLabel, averageValue)
                }
            }
        }

        val resultPoints = mutableListOf<ChartPoint>()
        var fakeTimestamp = 0L

        // Проходимо по порядку від Пн (1) до Нд (7) і додаємо лише ті дні, які є в базі
        for (i in 1..7) {
            val data = dayPointsMap[i]
            if (data != null) {
                resultPoints.add(
                    ChartPoint(
                        xLabel = data.first, // Сюди запишеться "Пн", "Вв", "Ср"...
                        value = data.second, // Середнє арифметичне
                        timestamp = fakeTimestamp++
                    )
                )
            }
        }

        return resultPoints
    }

    private fun aggregateGenericData(rawTelemetry: List<org.hataplus.project.models.TelemetryResponse>, period: String): List<ChartPoint> {
        return rawTelemetry.map {
            ChartPoint(
                xLabel = formatLabelWithStrings(it.time, period),
                value = it.value,
                timestamp = parseStringToFakeLong(it.time)
            )
        }.sortedBy { it.timestamp }
    }

    private fun parseStringToFakeLong(timeStr: String): Long {
        return try {
            val digits = timeStr.filter { it.isDigit() }
            digits.toLong()
        } catch (e: Exception) {
            kotlin.time.TimeSource.Monotonic.markNow().elapsedNow().inWholeMilliseconds
        }
    }

    private fun formatLabelWithStrings(timeStr: String, period: String): String {
        return try {
            if (timeStr.contains("T")) {
                val datePart = timeStr.substringBefore("T")
                val timePart = timeStr.substringAfter("T")

                if (period == "D") {
                    timePart.take(5)
                } else {
                    val parts = datePart.split("-")
                    if (parts.size == 3) "${parts[2]}.${parts[1]}" else datePart
                }
            } else {
                timeStr.take(5)
            }
        } catch (e: Exception) {
            timeStr.take(5)
        }
    }
}