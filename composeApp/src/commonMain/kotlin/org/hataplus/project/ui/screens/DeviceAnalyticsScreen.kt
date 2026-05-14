package org.hataplus.project.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.NativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.EspDeviceData
import org.hataplus.project.models.TelemetryResponse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAnalyticsScreen(
    macAddress: String,
    repository: TelemetryRepository,
    onBackClick: () -> Unit
) {
    val viewModel: DeviceAnalyticsViewModel = viewModel(
        factory = DeviceAnalyticsViewModelFactory(repository, macAddress)
    )

    val uiState by viewModel.uiState.collectAsState()
    val currentData by viewModel.currentData.collectAsState()
    val selectedPeriod by viewModel.selectedPeriod.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Аналітика пристрою") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InfoCard(label = "Температура", value = "${currentData?.temperature ?: "--"}°C", color = Color(0xFFFF5722))
                InfoCard(label = "Вологість", value = "${currentData?.humidity ?: "--"}%", color = Color(0xFF2196F3))
            }

            Spacer(modifier = Modifier.height(24.dp))

            PeriodSelector(
                selectedPeriod = selectedPeriod,
                onPeriodSelected = { viewModel.loadHistory(it) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (val state = uiState) {
                is AnalyticsUiState.Loading -> CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                is AnalyticsUiState.Success -> DeviceChart(history = state.history)
                is AnalyticsUiState.Error -> Text(text = state.message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ==================== КАРТКИ ====================
@Composable
fun InfoCard(label: String, value: String, color: Color) {
    Card(
        modifier = Modifier.width(160.dp).height(100.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.headlineMedium, color = color)
            Text(text = label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ==================== СЕЛЕКТОР ====================
@Composable
fun PeriodSelector(
    selectedPeriod: String,
    onPeriodSelected: (String) -> Unit
) {
    val periods = listOf("day" to "День", "week" to "Тиждень", "month" to "Місяць", "year" to "Рік")

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        periods.forEach { (key, label) ->
            FilterChip(
                selected = selectedPeriod == key,
                onClick = { onPeriodSelected(key) },
                label = { Text(label) }
            )
        }
    }
}

// ==================== ГРАФІК ====================
// ==================== ГРАФІК (ПРОСТИЙ ВАРІАНТ) ====================
@Composable
fun DeviceChart(history: List<TelemetryResponse>) {
    val temperatureData = history.filter { it.type == "temperature" }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Температура (°C)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (temperatureData.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Немає даних для графіка", color = Color.Gray)
                }
            } else {
                SimpleTemperatureChart(data = temperatureData)
            }
        }
    }
}

@Composable
private fun SimpleTemperatureChart(data: List<TelemetryResponse>) {
    val points = remember(data) { data.sortedBy { it.time } }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
    ) {
        val width = size.width
        val height = size.height
        val padding = 40f

        if (points.isEmpty()) return@Canvas

        val values = points.map { it.value }
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 40.0
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        val xStep = (width - padding * 2) / (points.size - 1).coerceAtLeast(1)

        val pathPoints = points.mapIndexed { index, item ->
            val x = padding + index * xStep
            val normalized = ((item.value - minVal) / range).toFloat()
            val y = padding + (height - padding * 2) * (1 - normalized)
            Offset(x, y)
        }

        // Сітка
        for (i in 0..4) {
            val y = padding + (height - padding * 2) * i / 4
            drawLine(
                color = Color.LightGray.copy(alpha = 0.6f),
                start = Offset(padding, y),
                end = Offset(width - padding, y),
                strokeWidth = 1f
            )
        }

        // Лінія графіка
        for (i in 0 until pathPoints.size - 1) {
            drawLine(
                color = Color(0xFF2196F3),
                start = pathPoints[i],
                end = pathPoints[i + 1],
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }

        // Точки
        pathPoints.forEach { point ->
            drawCircle(color = Color.White, radius = 7f, center = point)
            drawCircle(color = Color(0xFF2196F3), radius = 4.5f, center = point)
        }
    }
}


