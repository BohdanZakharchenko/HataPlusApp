package org.hataplus.project.ui.screens



import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.EspDeviceData
import org.hataplus.project.models.TelemetryResponse

sealed class AnalyticsUiState {
    object Loading : AnalyticsUiState()
    data class Success(val history: List<TelemetryResponse>) : AnalyticsUiState() // Змінено тип
    data class Error(val message: String) : AnalyticsUiState()
}

class DeviceAnalyticsViewModel(
    private val repository: TelemetryRepository,
    private val macAddress: String
) : ViewModel() {

    // Стан для графіка (історичні дані)
    private val _uiState = MutableStateFlow<AnalyticsUiState>(AnalyticsUiState.Loading)
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    // Поточні дані (оновлюються через WebSocket)
    private val _currentData = MutableStateFlow<EspDeviceData?>(null)
    val currentData: StateFlow<EspDeviceData?> = _currentData.asStateFlow()

    // Обраний період (D, W, M, Y)
    private val _selectedPeriod = MutableStateFlow("day")
    val selectedPeriod: StateFlow<String> = _selectedPeriod.asStateFlow()

    init {
        loadHistory()
        observeLiveUpdates()
    }

    /**
     * Завантаження даних з бекенду для графіка
     */
    fun loadHistory(period: String = _selectedPeriod.value) {
        viewModelScope.launch {
            _selectedPeriod.value = period
            _uiState.value = AnalyticsUiState.Loading
            try {
                // Викликаємо метод репозиторію (його треба додати в TelemetryRepository)
                val history = repository.getDeviceHistory(macAddress, period)
                _uiState.value = AnalyticsUiState.Success(history)
            } catch (e: Exception) {
                _uiState.value = AnalyticsUiState.Error("Не вдалося завантажити дані: ${e.message}")
            }
        }
    }

    /**
     * Підписка на WebSocket для "живого" оновлення верхніх карток
     */
    private fun observeLiveUpdates() {
        viewModelScope.launch {
            repository.observeTelemetry()
                .filter { it.macAddress.equals(macAddress, ignoreCase = true) }
                .collect { liveData ->
                    _currentData.value = liveData
                }
        }
    }

    // Функція для зміни періоду з екрану
    fun changePeriod(newPeriod: String) {
        if (_selectedPeriod.value != newPeriod) {
            loadHistory(newPeriod)
        }
    }
}