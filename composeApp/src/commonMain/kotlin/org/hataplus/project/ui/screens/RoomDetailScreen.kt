package org.hataplus.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hataplus.project.models.DeviceWithTelemetry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDetailScreen(
    roomName: String,
    devices: List<DeviceWithTelemetry>, //
    onAddDeviceClick: () -> Unit,
    onBackClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(roomName) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
            Text(
                text = "Перелік усіх під'єднаних пристроїв",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(
                    items = devices,
                    key = { it.macAddress }
                ) { device ->
                    DeviceListItem(device)
                }

                item {
                    Button(
                        onClick = onAddDeviceClick,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF0F0F0),
                            contentColor = Color.Black
                        )
                    ) {
                        Text("+", fontSize = 24.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceListItem(device: DeviceWithTelemetry) {
    val isOnline = device.status.equals("online", ignoreCase = true)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOnline) Color.White else Color(0xFFF5F5F5)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (isOnline) Color(0xFF4CAF50) else Color.LightGray, CircleShape)
            )

            Spacer(Modifier.width(16.dp))

            Column {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isOnline) Color.Black else Color.Gray
                )

                if (!isOnline) {
                    Text(
                        text = "Offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    val deviceType = device.type?.uppercase() ?: ""
                    if (deviceType == "TEMPERATURE" || deviceType == "SENSOR") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "🌡 ${device.lastTemperature ?: "0.0"}°C",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1976D2)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = "|", color = Color.LightGray)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "💧 ${device.lastHumidity ?: "--"}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF0288D1)
                            )
                        }
                    } else {
                        Text(
                            text = "Online",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }
            }
        }
    }
}