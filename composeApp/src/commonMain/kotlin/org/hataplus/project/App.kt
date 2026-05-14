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
import org.hataplus.project.viewmodel.DeviceAnalyticsViewModel

@Composable
fun App() {
    println("!!!!!!!!!!!!LOG!!!!!!!!!!!!!!")

    MaterialTheme {
        val homeFacade = remember { ServiceLocatorImpl.provideHomeFacade() }

        // Отримуємо репозиторій для екрану аналітики
        val telemetryRepository = remember { ServiceLocatorImpl.provideTelemetryRepository() }

        val scope = rememberCoroutineScope()

        var currentRoom by remember { mutableStateOf<RoomDto?>(null) }
        var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
        var devices by remember { mutableStateOf<List<DeviceWithTelemetry>>(emptyList()) }

        // === СТАНИ ДЛЯ АНАЛІТИКИ ===
        var currentAnalyticsDevice by remember { mutableStateOf<DeviceWithTelemetry?>(null) }
        var showAnalytics by remember { mutableStateOf(false) }

        // Стан для діалогу додавання кімнат
        var isAddRoomDialogOpen by remember { mutableStateOf(false) }

        // Стан для переходу на екран додавання пристрою
        var isAddingDevice by remember { mutableStateOf(false) }

        // Завантаження даних
        LaunchedEffect(currentRoom) {
            if (currentRoom == null) {
                rooms = homeFacade.getAllRooms()
            } else {
                // 1. Завантажуємо початковий стан пристроїв з БД
                devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)

                // 2. Активуємо WebSocket і підписуємось на оновлення
                homeFacade.observeTelemetry()
                    .onEach { liveData: EspDeviceData ->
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
                    .launchIn(this)
            }
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                when {
                    // ==================== ЕКРАН АНАЛІТИКИ ====================
                    // Усередині when в App.kt
                    showAnalytics && currentAnalyticsDevice != null -> {
                        val device = currentAnalyticsDevice!!
                        val viewModel = remember(device.macAddress) {
                            DeviceAnalyticsViewModel(device.macAddress, telemetryRepository)
                        }

                        val history by viewModel.historyData.collectAsState()
                        val period by viewModel.selectedPeriod.collectAsState()

                        DeviceAnalyticsScreen(
                            macAddress = device.macAddress,
                            historyData = history,
                            selectedPeriod = period,
                            onPeriodSelected = { viewModel.changePeriod(it) },
                            onBackClick = {
                                showAnalytics = false
                                currentAnalyticsDevice = null
                            }
                        )
                    }

                    // ==================== ЕКРАН ДОДАВАННЯ ПРИСТРОЮ ====================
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

                    // ==================== ЕКРАН ДЕТАЛЕЙ КІМНАТИ ====================
                    currentRoom != null -> {
                        RoomDetailScreen(
                            roomName = currentRoom!!.name,
                            devices = devices,
                            onBackClick = { currentRoom = null },
                            onAddDeviceClick = { isAddingDevice = true },
                            onDeviceAnalyticsClick = { device ->
                                // Переходимо на аналітику тільки якщо пристрій підтримує її
                                val typeUpper = device.type?.uppercase() ?: ""
                                if (typeUpper.contains("TEMPERATURE") ||
                                    typeUpper.contains("SENSOR") ||
                                    typeUpper.contains("DHT")) {

                                    currentAnalyticsDevice = device
                                    showAnalytics = true
                                } else {
                                    // Можна показати повідомлення, що аналітика ще не реалізована
                                    println("Аналітика для пристрою типу $typeUpper ще не реалізована")
                                }
                            }
                        )
                    }

                    // ==================== ГОЛОВНИЙ ЕКРАН ====================
                    else -> {
                        HomeScreen(
                            rooms = rooms,
                            onRoomClick = { currentRoom = it },
                            onAddRoomClick = { isAddRoomDialogOpen = true }
                        )
                    }
                }

                // Діалог додавання кімнати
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