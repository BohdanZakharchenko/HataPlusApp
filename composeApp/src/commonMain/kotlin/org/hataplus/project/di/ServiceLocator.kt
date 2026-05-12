package org.hataplus.project.di


import org.hataplus.project.data.ApiClient
import org.hataplus.project.data.TelemetryRepositoryImpl
import org.hataplus.project.domain.HomeFacade
import org.hataplus.project.domain.TelemetryRepository

object ServiceLocatorImpl {

    // Створюємо єдиний екземпляр ApiClient для всього додатка
    private val apiClient by lazy { ApiClient() }

    // Створюємо репозиторій, передаючи в нього наш клієнт
    private fun provideTelemetryRepository(): TelemetryRepository {
        return TelemetryRepositoryImpl(apiClient)
    }

    /**
     * Головний метод для UI-шару.
     * Повертає Фасад, який інкапсулює всю логіку роботи з даними.
     */
    fun provideHomeFacade(): HomeFacade {
        return HomeFacade(provideTelemetryRepository())
    }

}