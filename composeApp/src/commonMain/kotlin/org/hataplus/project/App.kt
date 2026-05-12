package org.hataplus.project

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.hataplus.project.di.ServiceLocatorImpl
import org.hataplus.project.ui.screens.*
import org.hataplus.project.models.*
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.launchIn
import org.hataplus.project.models.*

@Composable
fun App() {
    println("!!!!!!!!!!!!LOG!!!!!!!!!!!!!!")
    MaterialTheme {
        val homeFacade = remember { ServiceLocatorImpl.provideHomeFacade() }
        val scope = rememberCoroutineScope()

        var currentRoom by remember { mutableStateOf<RoomDto?>(null) }
        var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
        var devices by remember { mutableStateOf<List<DeviceWithTelemetry>>(emptyList()) }

        // Стан для діалогу додавання кімнат
        var isAddRoomDialogOpen by remember { mutableStateOf(false) }

        // Стан для переходу на екран додавання пристрою
        var isAddingDevice by remember { mutableStateOf(false) }

        // Завантаження даних
        // У App.kt змініть блок LaunchedEffect
        // У файлі App.kt
        LaunchedEffect(currentRoom) {
            if (currentRoom == null) {
                rooms = homeFacade.getAllRooms()
            } else {
                // 1. Завантажуємо початковий стан пристроїв з БД
                devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)

                // 2. Активуємо WebSocket і підписуємось на оновлення
                homeFacade.observeTelemetry()
                    .onEach { liveData: EspDeviceData ->
                        // Цей блок виконається, коли прийдуть нові дані від ESP32
                        println("📱 Оновлення для MAC: ${liveData.macAddress}")

                        devices = devices.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {
                                device.copy(
                                    lastTemperature = liveData.temperature,
                                    lastHumidity = liveData.humidity,
                                    status = "online"
                                )
                            } else device
                        }
                    }
                    .launchIn(this) // Потік працюватиме, поки активний цей LaunchedEffect
            }
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                when {
                    isAddingDevice -> {
                        AddDeviceScreen(
                            onRefreshDiscovered = { type ->
                                homeFacade.getDiscoveredDevices(type)
                            },
                            onBackClick = { isAddingDevice = false },
                            onDeviceConfigured = { name, type, mac ->
                                scope.launch {
                                    homeFacade.addDevice(name, type, mac, currentRoom!!.roomId!!)
                                    devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)
                                    isAddingDevice = false
                                }
                            }
                        )
                    }

                    // 2. Екран деталей кімнати (список пристроїв)
                    currentRoom != null -> {
                        RoomDetailScreen(
                            roomName = currentRoom!!.name,
                            devices = devices,
                            onBackClick = { currentRoom = null },
                            onAddDeviceClick = { isAddingDevice = true }
                        )
                    }

                    // 3. Головний екран (список кімнат)
                    else -> {
                        HomeScreen(
                            rooms = rooms,
                            onRoomClick = { currentRoom = it },
                            onAddRoomClick = { isAddRoomDialogOpen = true }
                        )
                    }
                }

                // Діалог лише для створення нової КІМНАТИ
                if (isAddRoomDialogOpen) {
                    AddItemDialog(
                        isRoom = true,
                        onDismiss = { isAddRoomDialogOpen = false },
                        onConfirm = { name ->
                            scope.launch {
                                homeFacade.addRoom(name)
                                rooms = homeFacade.getAllRooms()
                                isAddRoomDialogOpen = false
                            }
                        }
                    )
                }
            }
        }
    }
}