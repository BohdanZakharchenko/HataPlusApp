package org.hataplus.project.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.viewmodel.DeviceAnalyticsViewModel
import kotlin.reflect.KClass

class DeviceAnalyticsViewModelFactory(
    private val repository: TelemetryRepository,
    private val macAddress: String
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        return DeviceAnalyticsViewModel(macAddress, repository) as T
    }
}