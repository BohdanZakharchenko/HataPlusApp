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
    MaterialTheme {
        val homeFacade = remember { ServiceLocatorImpl.provideHomeFacade() }
        val telemetryRepository = remember { ServiceLocatorImpl.provideTelemetryRepository() }

        val scope = rememberCoroutineScope()

        var currentRoom by remember { mutableStateOf<RoomDto?>(null) }
        var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
        var devices by remember { mutableStateOf<List<DeviceWithTelemetry>>(emptyList()) }

        // Стани навігації
        var currentAnalyticsDevice by remember { mutableStateOf<DeviceWithTelemetry?>(null) }
        var showAnalytics by remember { mutableStateOf(false) }
        var isAddRoomDialogOpen by remember { mutableStateOf(false) }
        var isAddingDevice by remember { mutableStateOf(false) }

        // Завантаження даних
        LaunchedEffect(currentRoom) {
            if (currentRoom == null) {
                rooms = homeFacade.getAllRooms()
            } else {
                devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)

                homeFacade.observeTelemetry()
                    .onEach { liveData: EspDeviceData ->
                        devices = devices.map { device ->
                            if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {
                                device.copy(
                                    lastTemperature = liveData.temperature,
                                    lastHumidity = liveData.humidity,
                                    status = "online",
                                    socketState = liveData.socketState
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
                    // ==================== ЕКРАН ДОДАВАННЯ ПРИСТРОЮ ====================
                    isAddingDevice -> {
                        AddDeviceScreen(
                            onRefreshDiscovered = { type ->
                                homeFacade.getDiscoveredDevices(type)
                            },
                            onBackClick = { isAddingDevice = false },
                            onDeviceConfigured = { name, type, mac ->
                                scope.launch {
                                    if (currentRoom != null) {
                                        homeFacade.addDevice(name, type, mac, currentRoom!!.roomId!!)
                                        devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)
                                    }
                                    isAddingDevice = false
                                }
                            }
                        )
                    }

                    // ==================== ЕКРАН АНАЛІТИКИ ====================
                    showAnalytics && currentAnalyticsDevice != null -> {
                        val device = currentAnalyticsDevice!!

                        val analyticsViewModel = remember(device.macAddress) {
                            DeviceAnalyticsViewModel(
                                macAddress = device.macAddress,
                                deviceId = device.deviceId,
                                repository = telemetryRepository
                            )
                        }

                        val uiState by analyticsViewModel.uiState.collectAsState()

                        DeviceAnalyticsScreen(
                            deviceName = device.name,
                            deviceType = device.type,
                            deviceId = device.deviceId,
                            macAddress = device.macAddress,
                            initialSocketState = device.socketState,
                            uiState = uiState,
                            onPeriodSelected = { analyticsViewModel.changePeriod(it) },
                            onToggleSocket = { _, currentState -> analyticsViewModel.toggleSocket(currentState) },
                            onBackClick = {
                                showAnalytics = false
                                currentAnalyticsDevice = null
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
                                val typeUpper = device.type?.uppercase() ?: ""
                                if (typeUpper.contains("SOCKET") ||
                                    typeUpper.contains("TEMPERATURE") ||
                                    typeUpper.contains("SENSOR") ||
                                    typeUpper.contains("DHT")) {

                                    currentAnalyticsDevice = device
                                    showAnalytics = true
                                } else {
                                    println("⚠️ Аналітика для $typeUpper ще не реалізована")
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