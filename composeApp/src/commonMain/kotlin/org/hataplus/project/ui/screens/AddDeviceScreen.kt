package org.hataplus.project.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.hataplus.project.ui.screens.components.HataTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDeviceScreen(
    onRefreshDiscovered: suspend (String) -> List<String>,
    onDeviceConfigured: (name: String, type: String, macAddress: String) -> Unit,
    onBackClick: () -> Unit
) {
    var selectedType by remember { mutableStateOf<String?>(null) }
    var deviceName by remember { mutableStateOf("") }
    var selectedMac by remember { mutableStateOf("") }

    var discoveredDevices by remember { mutableStateOf<List<String>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val types = listOf(
        "TEMPERATURE" to "🌡️",
        "LIGHTING" to "💡",
        "SOCKET" to "🔌",
        "SECURITY" to "🛡️"
    )

    // Автоматичний пошук при зміні типу пристрою
    LaunchedEffect(selectedType) {
        if (selectedType != null) {
            try {
                isScanning = true
                println("HataPlusLog: Початок автоматичного сканування для $selectedType")
                discoveredDevices = onRefreshDiscovered(selectedType!!)
                println("HataPlusLog: Успішно знайдено ${discoveredDevices.size} пристроїв")
            } catch (e: Exception) {
                // Виводимо детальну помилку в консоль
                println("HataPlusCRASH: Помилка автоматичного пошуку!")
                println("HataPlusCRASH: Message: ${e.message}")
                e.printStackTrace()
            } finally {
                isScanning = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Додати пристрій") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (selectedType != null) {
                        IconButton(onClick = {
                            scope.launch {
                                try {
                                    isScanning = true
                                    println("HataPlusLog: Ручне оновлення списку...")
                                    discoveredDevices = onRefreshDiscovered(selectedType!!)
                                } catch (e: Exception) {
                                    println("HataPlusCRASH: Помилка ручного оновлення!")
                                    e.printStackTrace()
                                } finally {
                                    isScanning = false
                                }
                            }
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (selectedType == null) {
                Text("Оберіть тип пристрою", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(16.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f)
                ) {
                    items(types) { (name, icon) ->
                        Card(
                            onClick = { selectedType = name },
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(icon, style = MaterialTheme.typography.displayMedium)
                                Text(name)
                            }
                        }
                    }
                }
            } else {
                Text("Налаштування $selectedType", style = MaterialTheme.typography.titleLarge)

                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Знайдені пристрої в мережі:", style = MaterialTheme.typography.labelLarge)

                        if (isScanning) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        } else if (discoveredDevices.isEmpty()) {
                            Text(
                                "Пристроїв не знайдено. Увімкніть ESP32...",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                                items(discoveredDevices) { mac ->
                                    ListItem(
                                        headlineContent = { Text(mac) },
                                        leadingContent = { Text("📡") },
                                        modifier = Modifier.clickable { selectedMac = mac },
                                        colors = ListItemDefaults.colors(
                                            containerColor = if (selectedMac == mac)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                HataTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = "Назва пристрою"
                )
                HataTextField(
                    value = selectedMac,
                    onValueChange = { selectedMac = it },
                    label = "ID пристрою (MAC-адреса)"
                )

                Button(
                    onClick = {
                        try {
                            if (deviceName.isNotBlank() && selectedMac.isNotBlank()) {
                                onDeviceConfigured(deviceName, selectedType!!, selectedMac)
                            }
                        } catch (e: Exception) {
                            println("HataPlusCRASH: Помилка при збереженні пристрою!")
                            e.printStackTrace()
                        }
                    },
                    enabled = deviceName.isNotBlank() && selectedMac.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                ) {
                    Text("Підключити пристрій")
                }
            }
        }
    }
}