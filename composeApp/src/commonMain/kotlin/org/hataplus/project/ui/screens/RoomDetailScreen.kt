package org.hataplus.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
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
    devices: List<DeviceWithTelemetry>,
    canAddDevice: Boolean,
    onAddDeviceClick: () -> Unit,
    onBackClick: () -> Unit,
    onDeviceAnalyticsClick: (DeviceWithTelemetry) -> Unit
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
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Перелік усіх під'єднаних пристроїв",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(
                    items = devices,
                    key = { device -> "${device.macAddress}_${device.status}" }
                ) { device ->
                    DeviceListItem(
                        device = device,
                        onAnalyticsClick = onDeviceAnalyticsClick
                    )
                }

                if (canAddDevice) {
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
}

@Composable
fun DeviceListItem(
    device: DeviceWithTelemetry,
    onAnalyticsClick: (DeviceWithTelemetry) -> Unit
) {
    val isOnline = device.status.equals("online", ignoreCase = true)
    val deviceTypeUpper = device.type?.uppercase() ?: ""

    val isAnalyzable = deviceTypeUpper.contains("SMART_PLUG_BASIC") ||
            deviceTypeUpper.contains("TEMPERATURE") ||
            deviceTypeUpper.contains("SENSOR") ||
            deviceTypeUpper.contains("DHT")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(enabled = isAnalyzable && isOnline) {
                onAnalyticsClick(device)
            },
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
                    .background(
                        if (isOnline) Color(0xFF4CAF50) else Color.LightGray,
                        CircleShape
                    )
            )

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isOnline) Color.Black else Color.Gray
                )

                if (!isOnline) {
                    Text("Offline", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                } else if (deviceTypeUpper.contains("TEMPERATURE") || deviceTypeUpper.contains("SENSOR")) {
                    Row {
                        Text("🌡 ${device.lastTemperature ?: "--"}°C", color = Color(0xFF1976D2))
                        Spacer(Modifier.width(8.dp))
                        Text("|", color = Color.LightGray)
                        Spacer(Modifier.width(8.dp))
                        Text("💧 ${device.lastHumidity ?: "--"}%", color = Color(0xFF0288D1))
                    }
                } else {
                    Text("Online", color = Color(0xFF4CAF50))
                }
            }

            if (isAnalyzable && isOnline) {
                IconButton(onClick = { onAnalyticsClick(device) }) {
                    Icon(
                        Icons.Default.Analytics,
                        contentDescription = "Аналітика",
                        tint = Color(0xFF1976D2)
                    )
                }
            }
        }
    }
}
