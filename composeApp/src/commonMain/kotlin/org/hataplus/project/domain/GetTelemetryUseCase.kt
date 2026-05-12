package org.hataplus.project.domain

class GetTelemetryUseCase(private val repository: TelemetryRepository) {
    suspend operator fun invoke(device: String): List<TelemetryData> {
        return repository.getTelemetry(device)
    }
}