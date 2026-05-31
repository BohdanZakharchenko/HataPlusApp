package org.hataplus.project.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch // Переконайся, що цей імпорт є!
import org.hataplus.project.ui.screens.components.HataTextField

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onLoginFailed: (String) -> Unit,
    onLoginClick: suspend (String, String) -> Boolean
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Вхід у HataPlus+", style = MaterialTheme.typography.headlineLarge)
            Spacer(modifier = Modifier.height(32.dp))

            HataTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email"
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Пароль") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(32.dp))

            if (isLoading) {
                CircularProgressIndicator()
            } else {
                Button(
                    onClick = {
                        if (email.isNotBlank() && password.isNotBlank()) {
                            isLoading = true
                            // Використовуємо вже створений скоуп з початку функції
                            scope.launch {
                                try {
                                    val success = onLoginClick(email, password)
                                    isLoading = false
                                    if (success) {
                                        onLoginSuccess()
                                    } else {
                                        onLoginFailed("Невірний логін або пароль")
                                    }
                                } catch (e: Exception) {
                                    isLoading = false
                                    onLoginFailed("Помилка з'єднання з сервером")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Увійти")
                }
            }
        }
    }
}