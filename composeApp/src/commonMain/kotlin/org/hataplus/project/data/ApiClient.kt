package org.hataplus.project.data

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.http.contentType

import io.ktor.serialization.JsonConvertException
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.hataplus.project.AppConfig
import org.hataplus.project.domain.TelemetryData
import org.hataplus.project.models.*
import org.hataplus.project.AppConfig.httpUrl

class ApiClient {
    private fun HttpClientConfig<*>.installJson() {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                useAlternativeNames = false
                explicitNulls = false
            })
        }
    }

    private fun HttpRequestBuilder.attachAuth() {
        SessionManager.token?.let { token ->
            bearerAuth(token)
        }
    }

    val httpClient = HttpClient {
        install(WebSockets)
        install(HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 15000
        }
        installJson()
    }

    val client = HttpClient {
        installJson()
    }

    private val baseUrl = AppConfig.baseUrl

    // --- НОВІ МЕТОДИ АВТОРЫЗАЦІЇ ---

    suspend fun login(request: AuthRequest): AuthResponse? {
        return try {
            val response = client.post("$httpUrl/auth/login") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (response.status == HttpStatusCode.OK) {
                response.body<AuthResponse>()
            } else null
        } catch (e: Exception) {
            println("❌ Помилка авторизації: ${e.message}")
            null
        }
    }

    suspend fun registerGuest(request: RegisterGuestRequest): Boolean {
        return try {
            val response = httpClient.post("$httpUrl/auth/register-guest") {
                attachAuth()
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (response.status.isSuccess()) {
                true
            } else {
                println("❌ Реєстрація гостя неуспішна: ${response.status}. Body: ${response.bodyAsText()}")
                false
            }
        } catch (e: Exception) {
            println("❌ Помилка ApiClient при реєстрації гостя: ${e.message}")
            false
        }
    }
    /**
     * Універсальний метод для безпечного виконання запитів.
     * Він перевіряє статус відповіді та ловить виключення мережі/серіалізації.
     */
    private suspend inline fun <reified T> safeRequest(block: () -> HttpResponse): T? {
        return try {
            val response = block()
            if (response.status.isSuccess()) {
                response.body<T>()
            } else {
                // Тут можна додати логування помилок сервера (4xx, 5xx)
                println("Server error: ${response.status}")
                null
            }
        } catch (e: JsonConvertException) {
            println("Serialization error: ${e.message}") // Саме тут ми ловимо ваш краш
            null
        } catch (e: Exception) {
            println("Network or unexpected error: ${e.message}")
            null
        }
    }

    suspend fun getTelemetry(deviceName: String): List<TelemetryData> {
        return safeRequest {
            client.get("$httpUrl/telemetry/$deviceName") {
                attachAuth()
            }
        } ?: emptyList()
    }

    suspend fun getRooms(): List<RoomDto> {
        return safeRequest {
            client.get("$httpUrl/rooms") {
                attachAuth()
            }
        } ?: emptyList()
    }

    suspend fun getDevices(roomId: Int): List<DeviceWithTelemetry> {
        return safeRequest {
            client.get("$httpUrl/rooms/$roomId/devices") {
                attachAuth()
            }
        } ?: emptyList()
    }

    suspend fun createRoom(room: RoomDto): RoomDto? {
        return safeRequest {
            client.post("$httpUrl/rooms") {
                attachAuth()
                contentType(ContentType.Application.Json)
                setBody(room)
            }
        }
    }

    suspend fun createDevice(roomId: Int, name: String, type: String, macAddress: String): DeviceWithTelemetry? {
        return safeRequest {
            client.post("$httpUrl/devices") {
                attachAuth()
                contentType(ContentType.Application.Json)
                setBody(DeviceCreateDto(
                    roomId = roomId,
                    name = name,
                    type = type,
                    macAddress = macAddress
                ))
            }
        }
    }

    suspend fun getDiscoveredDevices(type: String): List<String> {
        return client.get("$httpUrl/devices/discovered") {
            attachAuth()
            parameter("type", type) // Додаємо параметр ?type=SENSOR або ?type=SOCKET
        }.body()
    }

    suspend fun getDeviceHistory(macAddress: String, period: String): List<EspDeviceData> {
        return try {
            client.get("$httpUrl/devices/$macAddress/history") {
                attachAuth()
                parameter("period", period)
            }.body()
        } catch (e: Exception) {
            println("API Error getDeviceHistory: ${e.message}")
            emptyList()
        }
    }

    suspend fun sendDeviceCommand(commandRequest: DeviceCommandRequest): Boolean {
        return try {
            val response = httpClient.post("$httpUrl/devices/command") {  // ← використовуй httpClient
                attachAuth()
                contentType(ContentType.Application.Json)
                setBody(commandRequest)
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            println("❌ Помилка ApiClient при відправці команди: ${e.message}")
            e.printStackTrace()
            false
        }
    }
}
