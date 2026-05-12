package org.hataplus.project

object AppConfig {
    // Зараз це константа, але в майбутньому тут буде логіка
    // отримання значення з налаштувань користувача
    var baseUrl: String = "api.hataplus.org"

    val httpUrl: String get() = "https://$baseUrl/api"
    val wsUrl: String get() = "wss://$baseUrl/ws/devices"

}