package org.hataplus.project.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.TelemetryResponse // Імпортуємо правильну модель

class DeviceAnalyticsViewModel(
    private val macAddress: String,
    private val telemetryRepository: TelemetryRepository
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow("D")
    val selectedPeriod: StateFlow<String> = _selectedPeriod.asStateFlow()

    // ВИПРАВЛЕНО: тепер тип контейнера TelemetryResponse
    private val _historyData = MutableStateFlow<List<TelemetryResponse>>(emptyList())
    val historyData: StateFlow<List<TelemetryResponse>> = _historyData.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadHistory("D")
    }

    fun changePeriod(period: String) {
        _selectedPeriod.value = period
        loadHistory(period)
    }

    private fun loadHistory(period: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val data = telemetryRepository.getDeviceHistory(macAddress, period)
                _historyData.value = data
            } catch (e: Exception) {
                println("ViewModel Error: ${e.message}")
            } finally {
                _isLoading.value = false
            }
        }
    }
}