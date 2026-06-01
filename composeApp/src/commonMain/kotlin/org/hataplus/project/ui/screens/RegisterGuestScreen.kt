package org.hataplus.project.ui.screens


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.hataplus.project.models.DeviceAccessRequest
import org.hataplus.project.models.DeviceWithTelemetry
import org.hataplus.project.models.RegisterGuestRequest
import org.hataplus.project.ui.screens.components.HataTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterGuestScreen(
    allDevices: List<DeviceWithTelemetry>,
    onBackClick: () -> Unit,
    onRegisterConfirm: suspend (RegisterGuestRequest) -> Boolean,
    onSuccess: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    val devicePermissions = remember { mutableStateMapOf<Int, String>() }
    val permissionOptions = listOf(
        "NONE" to "Немає",
        "VIEW" to "Перегляд",
        "CONTROL" to "Керування"
    )
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Реєстрація гостя") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Створення акаунту для гостя",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                HataTextField(value = email, onValueChange = { email = it }, label = "Email гостя")
            }
            item {
                HataTextField(value = password, onValueChange = { password = it }, label = "Пароль")
            }
            item {
                HataTextField(value = phone, onValueChange = { phone = it }, label = "Номер телефону")
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Налаштування рівнів доступу:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            items(allDevices) { device ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(text = device.name, style = MaterialTheme.typography.bodyLarge)
                    Text(text = "MAC: ${device.macAddress}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val selectedPermission = devicePermissions[device.deviceId] ?: "NONE"
                        permissionOptions.forEach { (permission, label) ->
                            FilterChip(
                                selected = selectedPermission == permission,
                                onClick = {
                                    if (permission == "NONE") {
                                        devicePermissions.remove(device.deviceId)
                                    } else {
                                        devicePermissions[device.deviceId] = permission
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            item {
                errorMessage?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (isLoading) {
                    CircularProgressIndicator()
                } else {
                    Button(
                        onClick = {
                            if (email.isBlank() || password.isBlank() || phone.isBlank()) {
                                errorMessage = "Заповніть усі обов'язкові поля"
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null

                            // Запуск корутини для відправки на сервер
                            scope.launch {
                                val req = RegisterGuestRequest(
                                    email = email,
                                    password = password,
                                    phoneNum = phone,
                                    deviceAccesses = devicePermissions.map { (deviceId, permission) ->
                                        DeviceAccessRequest(
                                            deviceId = deviceId,
                                            permission = permission
                                        )
                                    }
                                )
                                val success = onRegisterConfirm(req)
                                isLoading = false
                                if (success) {
                                    onSuccess()
                                } else {
                                    errorMessage = "Помилка реєстрації. Можливо, Email зайнятий"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("Зареєструвати гостя")
                    }
                }
            }
        }
    }
}
