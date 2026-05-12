package org.hataplus.project.models


import kotlinx.serialization.Serializable

@Serializable
data class EspDeviceData(
    val temperature: Double, // Змінено на Double для точності
    val humidity: Double,
    val macAddress: String, // Використовуємо macAddress для ідентифікації в БД
    val type: String = "SENSOR"
)

/**
 * Модель для відправки історії показників (п. 8 User-stories)
 */
@Serializable
data class TelemetryResponse(
    val type: String,
    val value: Double,
    val time: String // ISO-дата для відображення графіків
)