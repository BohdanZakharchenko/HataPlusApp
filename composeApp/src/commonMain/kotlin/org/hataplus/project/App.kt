package org.hataplus.project

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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

        // === ЗМІННІ СТАНУ ===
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

        // Bottom Navigation
        var selectedTab by remember { mutableStateOf(0) } // 0 = Будинок, 1 = Обліковий запис
        var currentScreen by remember { mutableStateOf<String>("home") } // "home", "login", "room_detail", "register_guest"
        var allDevicesForManagement by remember { mutableStateOf<List<DeviceWithTelemetry>>(emptyList()) }
        val canManageHome = !userRole.equals("GUEST", ignoreCase = true)
        // Блок завантаження кімнат
        LaunchedEffect(currentRoom, isAuthenticated) {
            if (isAuthenticated && currentRoom == null) {
                rooms = homeFacade.getAllRooms()
            }
        }

        // Телеметрія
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
                        .collect()
                }
            }
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!isAuthenticated) {
                LoginScreen(
                    onLoginSuccess = {
                        isAuthenticated = true
                        userRole = SessionManager.role ?: "GUEST"
                        loginError = null
                    },
                    onLoginFailed = { error -> loginError = error },
                    onLoginClick = { email, pass -> homeFacade.login(email, pass) }
                )

                loginError?.let { error ->
                    AlertDialog(
                        onDismissRequest = { loginError = null },
                        confirmButton = { TextButton(onClick = { loginError = null }) { Text("OK") } },
                        title = { Text("Помилка авторизації") },
                        text = { Text(error) }
                    )
                }
            } else {
                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.height(48.dp),
                            tonalElevation = 0.dp
                        ) {
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Home, contentDescription = "Будинок") },
                                selected = selectedTab == 0,
                                onClick = {
                                    selectedTab = 0
                                    currentScreen = "home"
                                    currentRoom = null
                                    showAnalytics = false
                                    currentAnalyticsDevice = null
                                    isAddingDevice = false
                                },
                                alwaysShowLabel = false
                            )
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Person, contentDescription = "Обліковий запис") },
                                selected = selectedTab == 1,
                                onClick = {
                                    selectedTab = 1
                                    currentScreen = "account"
                                    currentRoom = null
                                    showAnalytics = false
                                    currentAnalyticsDevice = null
                                    isAddingDevice = false
                                },
                                alwaysShowLabel = false
                            )
                        }
                    }
                ) { paddingValues ->
                    Box(modifier = Modifier.padding(paddingValues)) {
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
                                    canAddDevice = canManageHome,
                                    onBackClick = { currentRoom = null },
                                    onAddDeviceClick = { isAddingDevice = true },
                                    onDeviceAnalyticsClick = { device ->
                                        val typeUpper = device.type?.uppercase() ?: ""
                                        val nameUpper = device.name?.uppercase() ?: ""

                                        // Розпізнавання розеток
                                        val isSocketDevice = typeUpper.contains("SOCKET") ||
                                                typeUpper.contains("PLUG") ||
                                                typeUpper.contains("SMART_PLUG") ||
                                                nameUpper.contains("SOCKET") ||
                                                nameUpper.contains("РОЗЕТКА") ||
                                                nameUpper.contains("PLUG")

                                        if (isSocketDevice ||
                                            typeUpper.contains("TEMPERATURE") ||
                                            typeUpper.contains("SENSOR") ||
                                            typeUpper.contains("DHT")) {

                                            currentAnalyticsDevice = device
                                            showAnalytics = true
                                        } else {
                                            println("⚠️ Пристрій ${device.name} (type: ${device.type}) не відкрито для аналітики")
                                        }
                                    }
                                )
                            }

                            currentScreen == "register_guest" -> {
                                RegisterGuestScreen(
                                    allDevices = allDevicesForManagement,
                                    onBackClick = {
                                        selectedTab = 1
                                        currentScreen = "account"
                                    },
                                    onRegisterConfirm = { request -> homeFacade.registerGuest(request) },
                                    onSuccess = {
                                        selectedTab = 1
                                        currentScreen = "account"
                                    }
                                )
                            }

                            selectedTab == 0 -> {
                                HomeScreen(
                                    rooms = rooms,
                                    onRoomClick = { currentRoom = it },
                                    onAddRoomClick = { isAddRoomDialogOpen = true },
                                    userRole = userRole,
                                    canManageHome = canManageHome,
                                    onAddGuestClick = { isAddGuestDialogOpen = true },
                                    onLogoutClick = {
                                        SessionManager.logout()
                                        isAuthenticated = false
                                        rooms = emptyList()
                                        currentRoom = null
                                    }
                                )
                            }

                            selectedTab == 1 -> {
                                AccountScreen(
                                    userRole = userRole,
                                    canRegisterGuests = canManageHome,
                                    onRegisterGuestClick = {
                                        scope.launch {
                                            val loadedRooms = if (rooms.isEmpty()) {
                                                homeFacade.getAllRooms().also { rooms = it }
                                            } else {
                                                rooms
                                            }

                                            allDevicesForManagement = loadedRooms.flatMap { room ->
                                                room.roomId?.let { homeFacade.getDevicesInRoom(it) } ?: emptyList()
                                            }

                                            selectedTab = 1
                                            currentScreen = "register_guest"
                                        }
                                    },
                                    onLogout = {
                                        SessionManager.logout()
                                        isAuthenticated = false
                                        rooms = emptyList()
                                        currentRoom = null
                                        currentScreen = "home"
                                        selectedTab = 0
                                    }
                                )
                            }
                        }

                        // Діалоги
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
}
