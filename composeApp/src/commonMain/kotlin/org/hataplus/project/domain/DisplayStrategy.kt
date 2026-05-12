package org.hataplus.project.domain


// Інтерфейс стратегії
interface DisplayStrategy {
    fun format(value: Double): String
}

// Стратегія для температури
class TemperatureStrategy : DisplayStrategy {
    override fun format(value: Double) = "${value.toInt()}°C"
}

// Стратегія за замовчуванням
class DefaultStrategy : DisplayStrategy {
    override fun format(value: Double) = "$value%"
}