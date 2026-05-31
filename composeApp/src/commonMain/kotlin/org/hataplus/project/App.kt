package org.hataplus.project

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch
import org.hataplus.project.di.ServiceLocatorImpl
import org.hataplus.project.ui.screens.*
import org.hataplus.project.ui.screens.components.AddGuestDialog
import org.hataplus.project.models.*
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.collect
import org.hataplus.project.data.*

@Composable
fun App() {
    MaterialTheme {
        val homeFacade = remember { ServiceLocatorImpl.provideHomeFacade() }
        val telemetryRepository = remember { ServiceLocatorImpl.provideTelemetryRepository() }

        val scope = rememberCoroutineScope()
        val lifecycleOwner = LocalLifecycleOwner.current

        // === ЗМІННІ СТАНУ АВТОРИЗАЦІЇ ===
        var isAuthenticated by remember { mutableStateOf(SessionManager.isAuthenticated()) }
        var userRole by remember { mutableStateOf(SessionManager.role ?: "GUEST") }
        var loginError by remember { mutableStateOf<String?>(null) }
        var isAddGuestDialogOpen by remember { mutableStateOf(false) }

        var currentRoom by remember { mutableStateOf<RoomDto?>(null) }
        var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
        var devices by remember { mutableStateOf<List<DeviceWithTelemetry>>(emptyList()) }

        var currentAnalyticsDevice by remember { mutableStateOf<DeviceWithTelemetry?>(null) }
        var showAnalytics by remember { mutableStateOf(false) }
        var isAddRoomDialogOpen by remember { mutableStateOf(false) }
        var isAddingDevice by remember { mutableStateOf(false) }

        // Блок завантаження початкових кімнат
        LaunchedEffect(currentRoom, isAuthenticated) {
            if (isAuthenticated && currentRoom == null) {
                rooms = homeFacade.getAllRooms()
            }
        }

        // БЕЗПЕЧНИЙ ЗБІР ТЕЛЕМЕТРІЇ З УРАХУВАННЯМ ЖИТТЄВОГО ЦИКЛУ
        // Як тільки додаток згортається (onStop), збір даних зупиняється і сокет закривається!
        LaunchedEffect(currentRoom, isAuthenticated, lifecycleOwner) {
            if (isAuthenticated && currentRoom != null) {
                devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)

                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    homeFacade.observeTelemetry()
                        .onEach { liveData: EspDeviceData ->
                            devices = devices.map { device ->
                                if (device.macAddress.equals(liveData.macAddress, ignoreCase = true)) {
                                    val newStatus = if (liveData.state?.lowercase() == "offline") "offline" else "online"

                                    device.copy(
                                        lastTemperature = if (liveData.temperature != 0.0) liveData.temperature else device.lastTemperature,
                                        lastHumidity = if (liveData.humidity != 0.0) liveData.humidity else device.lastHumidity,
                                        status = newStatus,
                                        socketState = liveData.socketState ?: device.socketState
                                    )
                                } else device
                            }
                        }
                        .collect() // Використовуємо collect всередині repeatOnLifecycle для правильного скасування корутини
                }
            }
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                if (!isAuthenticated) {
                    LoginScreen(
                        onLoginSuccess = {
                            isAuthenticated = true
                            userRole = SessionManager.role ?: "GUEST"
                            loginError = null
                        },
                        onLoginFailed = { error ->
                            loginError = error
                        },
                        onLoginClick = { email, pass ->
                            homeFacade.login(email, pass)
                        }
                    )

                    loginError?.let { error ->
                        AlertDialog(
                            onDismissRequest = { loginError = null },
                            confirmButton = { TextButton(onClick = { loginError = null }) { Text("OK") } },
                            title = { Text("Помилка авторизації") },
                            text = { Text(error) }
                        )
                    }
                }
                else {
                    when {
                        isAddingDevice -> {
                            AddDeviceScreen(
                                onRefreshDiscovered = { type -> homeFacade.getDiscoveredDevices(type) },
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

                        showAnalytics && currentAnalyticsDevice != null -> {
                            val device = currentAnalyticsDevice!!

                            val analyticsViewModel = remember(device.macAddress) {
                                org.hataplus.project.viewmodel.DeviceAnalyticsViewModel(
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
                                onToggleSocket = { currentState ->
                                    analyticsViewModel.toggleSocket(currentState)
                                },
                                onScheduleTimer = { action, time ->
                                    analyticsViewModel.scheduleTimer(action, time)
                                },
                                onDeleteSchedule = { scheduleId ->
                                    analyticsViewModel.deleteSchedule(scheduleId)
                                },
                                onBackClick = {
                                    showAnalytics = false
                                    currentAnalyticsDevice = null
                                    scope.launch {
                                        if (currentRoom != null) {
                                            devices = homeFacade.getDevicesInRoom(currentRoom!!.roomId!!)
                                        }
                                    }
                                }
                            )
                        }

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
                                    }
                                }
                            )
                        }

                        else -> {
                            HomeScreen(
                                rooms = rooms,
                                onRoomClick = { currentRoom = it },
                                onAddRoomClick = { isAddRoomDialogOpen = true },
                                userRole = userRole,
                                onAddGuestClick = { isAddGuestDialogOpen = true },
                                onLogoutClick = {
                                    SessionManager.logout()
                                    isAuthenticated = false
                                    rooms = emptyList()
                                    currentRoom = null
                                }
                            )
                        }
                    }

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

                    if (isAddGuestDialogOpen) {
                        AddGuestDialog(
                            onDismiss = { isAddGuestDialogOpen = false },
                            onConfirm = { email, password, phone ->
                                scope.launch {
                                    val isSuccess = homeFacade.registerGuest(email, password, phone)
                                    if (isSuccess) {
                                        isAddGuestDialogOpen = false
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}