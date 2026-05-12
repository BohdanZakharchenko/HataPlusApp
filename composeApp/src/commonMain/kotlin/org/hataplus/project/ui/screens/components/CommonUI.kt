package org.hataplus.project.ui.screens.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text // Виправлено: імпорт з Material3
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction // Виправлено: правильний шлях для Enter-кнопки

@Composable
fun HataTextField(
    value: String,
    onValueChange: (String) -> Unit, // Виправлено: зазвичай повертає Unit
    label: String
) {
    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) }, // Виправлено: прибрано Frame.Text
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Done // Встановлює кнопку "Готово"
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                focusManager.clearFocus() // Ховає клавіатуру
            }
        ),
        singleLine = true // Додано: щоб Enter не переносив рядок, а закривав клавіатуру
    )
}