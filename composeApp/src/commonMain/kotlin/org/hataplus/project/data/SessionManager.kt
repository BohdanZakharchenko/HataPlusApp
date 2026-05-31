package org.hataplus.project.data

import com.russhwolf.settings.Settings

object SessionManager {
    // Ініціалізація універсального сховища
    private val settings: Settings = Settings()

    var token: String?
        get() = settings.getStringOrNull("TOKEN_KEY")
        set(value) {
            if (value != null) {
                settings.putString("TOKEN_KEY", value)
            } else {
                settings.remove("TOKEN_KEY")
            }
        }

    var role: String?
        get() = settings.getStringOrNull("ROLE_KEY")
        set(value) {
            if (value != null) {
                settings.putString("ROLE_KEY", value)
            } else {
                settings.remove("ROLE_KEY")
            }
        }

    // Виправлений userId — без проблем з типами
    var userId: Int?
        get() = settings.getIntOrNull("USER_ID_KEY")
        set(value) {
            if (value != null) {
                settings.putInt("USER_ID_KEY", value)
            } else {
                settings.remove("USER_ID_KEY")
            }
        }

    fun isAuthenticated(): Boolean {
        return token != null
    }

    fun logout() {
        settings.remove("TOKEN_KEY")
        settings.remove("ROLE_KEY")
        settings.remove("USER_ID_KEY")
    }
}