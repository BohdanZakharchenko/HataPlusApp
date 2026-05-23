package org.hataplus.project.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MAC: $macAddress",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isSocket) {
                RenderSocketControls(
                    deviceId = deviceId,
                    currentState = uiState.liveSocketState ?: initialSocketState ?: false,
                    onToggleSocket = onToggleSocket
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
    onToggleSocket: (Int, Boolean) -> Unit
) {
    Spacer(modifier = Modifier.height(64.dp))

    Text(
        text = if (currentState) "Пристрій увімкнено" else "Пристрій вимкнено",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = if (currentState) Color(0xFF4CAF50) else Color.Gray
    )

    Spacer(modifier = Modifier.height(48.dp))

    FilledIconButton(
        onClick = { onToggleSocket(deviceId, currentState) },
        modifier = Modifier.size(180.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (currentState) Color(0xFF4CAF50) else Color(0xFFE0E0E0),
            contentColor = if (currentState) Color.White else Color.DarkGray
        )
    ) {
        Icon(
            imageVector = Icons.Default.PowerSettingsNew,
            contentDescription = "Перемикач",
            modifier = Modifier.size(80.dp)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))
    Text("Натисніть, щоб змінити стан", color = Color.Gray)
}

@Composable
private fun RenderSensorAnalytics(
    uiState: AnalyticsUiState,
    onPeriodSelected: (String) -> Unit
) {
    // Періоди
    val periods = listOf("D" to "День", "W" to "Тиждень", "M" to "Місяць", "Y" to "Рік")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        periods.forEach { (code, label) ->
            val selected = uiState.selectedPeriod == code
            Button(
                onClick = { onPeriodSelected(code) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.LightGray
                )
            ) {
                Text(label, color = if (selected) Color.White else Color.Black)
            }
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    if (uiState.isLoading) {
        CircularProgressIndicator()
    } else if (uiState.error != null) {
        Text("Помилка: ${uiState.error}", color = Color.Red)
    } else {
        val points = if (uiState.temperaturePoints.isNotEmpty()) uiState.temperaturePoints else uiState.humidityPoints
        val color = Color(0xFF1976D2)

        if (points.isEmpty()) {
            Text("Немає даних", color = Color.Gray)
        } else {
            KmpIsolatedChart(
                points = points,
                isTemperatureMode = true,
                lineChartColor = color,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun KmpIsolatedChart(
    points: List<ChartPoint>,
    isTemperatureMode: Boolean,
    lineChartColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.DarkGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)

    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas

        val left = 70f
        val right = 30f
        val top = 40f
        val bottom = 60f

        val w = size.width - left - right
        val h = size.height - top - bottom

        val values = points.map { it.value.toFloat() }
        val max = (values.maxOrNull() ?: 100f) * 1.05f
        val min = (values.minOrNull() ?: 0f) * 0.95f
        val range = if (max == min) 1f else max - min

        // Grid
        for (i in 0..4) {
            val y = top + h * (1 - i / 4f)
            drawLine(Color.LightGray, Offset(left, y), Offset(size.width - right, y), 1.5f)
            drawText(textMeasurer, "${(min + range * i / 4f).toInt()}", Offset(10f, y - 10f), labelStyle)
        }

        val offsets = points.mapIndexed { index, point ->
            val x = left + (index.toFloat() / (points.size - 1)) * w
            val y = top + h * (1 - ((point.value.toFloat() - min) / range))
            Offset(x, y)
        }

        // Line
        for (i in 0 until offsets.size - 1) {
            drawLine(lineChartColor, offsets[i], offsets[i + 1], strokeWidth = 5f, cap = StrokeCap.Round)
        }

        // Points
        offsets.forEach { drawCircle(lineChartColor, 6f, it) }
    }
}