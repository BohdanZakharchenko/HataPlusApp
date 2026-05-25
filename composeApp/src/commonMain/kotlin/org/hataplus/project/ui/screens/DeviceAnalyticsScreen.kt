package org.hataplus.project.ui.screens


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hataplus.project.viewmodel.AnalyticsUiState
import org.hataplus.project.viewmodel.ChartPoint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAnalyticsScreen(
    deviceName: String,
    deviceType: String,
    deviceId: Int,
    macAddress: String,
    initialSocketState: Boolean?,
    uiState: AnalyticsUiState,
    onPeriodSelected: (String) -> Unit,
    onToggleSocket: (Int, Boolean) -> Unit,
    onScheduleTimer: (Int, String, String) -> Unit,
    onBackClick: () -> Unit
) {
    val isSocket = deviceType.equals("SOCKET", ignoreCase = true)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(deviceName) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isSocket) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Card(colors = CardDefaults.cardColors(Color(0xFFE3F2FD))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Температура", color = Color.Gray)
                            Text(
                                uiState.liveTemperature?.let { "${it.toInt()}°C" } ?: "--°C",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }
                    Card(colors = CardDefaults.cardColors(Color(0xFFE1F5FE))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Вологість", color = Color.Gray)
                            Text(
                                uiState.liveHumidity?.let { "${it.toInt()}%" } ?: "--%",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0288D1)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (isSocket) {
                RenderSocketControls(
                    deviceId = deviceId,
                    currentState = uiState.liveSocketState ?: initialSocketState ?: false,
                    onToggleSocket = onToggleSocket,
                    onScheduleTimer = onScheduleTimer
                )
            } else {
                RenderSensorAnalytics(
                    uiState = uiState,
                    onPeriodSelected = onPeriodSelected
                )
            }
        }
    }
}

@Composable
private fun RenderSocketControls(
    deviceId: Int,
    currentState: Boolean,
    onToggleSocket: (Int, Boolean) -> Unit,
    onScheduleTimer: (Int, String, String) -> Unit
) {
    Spacer(modifier = Modifier.height(32.dp))

    Text(
        text = if (currentState) "Пристрій увімкнено" else "Пристрій вимкнено",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = if (currentState) Color(0xFF4CAF50) else Color.Gray
    )

    Spacer(modifier = Modifier.height(32.dp))

    // Основна кнопка (зменшена)
    FilledIconButton(
        onClick = { onToggleSocket(deviceId, currentState) },
        modifier = Modifier.size(140.dp),           // ← Зменшив
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (currentState) Color(0xFF4CAF50) else Color(0xFFE0E0E0)
        )
    ) {
        Icon(
            Icons.Default.PowerSettingsNew,
            contentDescription = null,
            modifier = Modifier.size(65.dp)         // ← Зменшив іконку
        )
    }

    Spacer(modifier = Modifier.height(40.dp))

    // === ТАЙМЕР ===
    Text(
        text = "Запланувати дію",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(12.dp))

    var selectedAction by remember { mutableStateOf<String?>(null) }
    var timeInput by remember { mutableStateOf("22:30") }

    // Toggle кнопки
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedAction == "ON",
            onClick = { selectedAction = if (selectedAction == "ON") null else "ON" },
            label = { Text("Увімкнути") },
            modifier = Modifier.weight(1f)
        )

        FilterChip(
            selected = selectedAction == "OFF",
            onClick = { selectedAction = if (selectedAction == "OFF") null else "OFF" },
            label = { Text("Вимкнути") },
            modifier = Modifier.weight(1f)
        )
    }

    // Поле часу + кнопка (з'являється після вибору)
    if (selectedAction != null) {
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = timeInput,
                onValueChange = { if (it.length <= 5) timeInput = it },
                label = { Text("Час (HH:mm)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    onScheduleTimer(deviceId, selectedAction!!, timeInput)
                    selectedAction = null
                }
            ) {
                Text("OK")
            }
        }
    }

    Spacer(modifier = Modifier.height(32.dp))
}

// ==================== SENSOR ANALYTICS ====================
@Composable
private fun RenderSensorAnalytics(
    uiState: AnalyticsUiState,
    onPeriodSelected: (String) -> Unit
) {
    val periods = listOf("D" to "День", "W" to "Тиждень", "M" to "Місяць")

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        periods.forEachIndexed { index, (code, label) ->
            SegmentedButton(
                selected = uiState.selectedPeriod == code,
                onClick = { onPeriodSelected(code) },
                shape = SegmentedButtonDefaults.itemShape(index, periods.size)
            ) {
                Text(label)
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    if (uiState.isLoading) {
        CircularProgressIndicator()
    } else if (uiState.error != null) {
        Text("Помилка: ${uiState.error}", color = Color.Red)
    } else {
        val isTempTab = true // можна зробити таби, але поки один графік на температуру, інший на вологість

        Column {
            Text("Температура (°C)", style = MaterialTheme.typography.titleMedium)
            KmpIsolatedChart(
                points = uiState.temperaturePoints,
                lineChartColor = Color(0xFF1976D2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text("Вологість (%)", style = MaterialTheme.typography.titleMedium)
            KmpIsolatedChart(
                points = uiState.humidityPoints,
                lineChartColor = Color(0xFF0288D1),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            )
        }
    }
}

// ==================== ПОКРАЩЕНИЙ ГРАФІК ====================
@Composable
fun KmpIsolatedChart(
    points: List<ChartPoint>,
    lineChartColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas

        val left = 60f
        val right = 30f
        val top = 30f
        val bottom = 50f

        val w = size.width - left - right
        val h = size.height - top - bottom

        val values = points.map { it.value.toFloat() }
        val max = (values.maxOrNull() ?: 100f) * 1.08f
        val min = (values.minOrNull() ?: 0f) * 0.92f
        val range = if (max == min) 1f else max - min

        // Сітка
        for (i in 0..5) {
            val y = top + h * (1 - i / 5f)
            drawLine(Color(0xFFE0E0E0), Offset(left, y), Offset(size.width - right, y), 1f)
            drawText(textMeasurer, "${(min + range * i / 5f).toInt()}", Offset(8f, y - 8f),
                TextStyle(color = Color.Gray, fontSize = 10.sp))
        }

        // Точки
        val offsets = points.mapIndexed { index, point ->
            val x = left + (index.toFloat() / (points.size - 1).coerceAtLeast(1)) * w
            val y = top + h * (1 - ((point.value.toFloat() - min) / range))
            Offset(x, y)
        }

        // Лінія
        for (i in 0 until offsets.size - 1) {
            drawLine(lineChartColor, offsets[i], offsets[i + 1], strokeWidth = 4f, cap = StrokeCap.Round)
        }

        // Точки
        offsets.forEach { drawCircle(lineChartColor, 5f, it) }

        // Підписи по X (адаптивно)
        if (points.size > 1) {
            val step = (points.size / 6).coerceAtLeast(1)
            points.forEachIndexed { index, point ->
                if (index % step == 0 || index == points.size - 1) {
                    val textLayout = textMeasurer.measure(point.xLabel, style = TextStyle(fontSize = 10.sp))
                    drawText(
                        textMeasurer = textMeasurer,
                        text = point.xLabel,
                        topLeft = Offset(offsets[index].x - textLayout.size.width / 2, size.height - 28f),
                        style = TextStyle(color = Color.Gray, fontSize = 10.sp)
                    )
                }
            }
        }
    }
}