package org.hataplus.project.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import io.ktor.websocket.Frame
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun AddGuestDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Frame.Text("Реєстрація нового Гістя") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HataTextField(value = email, onValueChange = { email = it }, label = "Email")
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true
                )
                HataTextField(value = phone, onValueChange = { phone = it }, label = "Номер телефону")
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(email, password, phone) }) { Text("Зареєструвати") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Скасувати") }
        }
    )
}