package org.hataplus.project.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
    macAddress: String,
    uiState: AnalyticsUiState,
    onPeriodSelected: (String) -> Unit,
    onBackClick: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Аналітика пристрою") },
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
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MAC-адреса: $macAddress",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("D" to "День", "W" to "Тиждень", "M" to "Місяць", "Y" to "Рік").forEach { (code, label) ->
                    val isSelected = uiState.selectedPeriod == code
                    Button(
                        onClick = { onPeriodSelected(code) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray
                        )
                    ) {
                        Text(label, color = if (isSelected) Color.White else Color.Black)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                    Box(modifier = Modifier.padding(12.dp)) { Text("Температура (°C)") }
                }
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                    Box(modifier = Modifier.padding(12.dp)) { Text("Вологість (%)") }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (uiState.isLoading) {
                CircularProgressIndicator()
            } else if (uiState.error != null) {
                Text("Помилка завантаження: ${uiState.error}", color = Color.Red)
            } else {
                val points = if (selectedTab == 0) uiState.temperaturePoints else uiState.humidityPoints

                if (points.isEmpty()) {
                    Text("Немає збереженої телеметрії для цього періоду", style = MaterialTheme.typography.bodyLarge)
                } else {
                    val activeColor = if (selectedTab == 0) Color(0xFFFF5722) else Color(0xFF2196F3)

                    KmpIsolatedChart(
                        points = points,
                        isTemperatureMode = selectedTab == 0,
                        lineChartColor = activeColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .background(Color(0xFFFBFBFB), shape = RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    )
                }
            }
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
    val labelStyle = TextStyle(
        color = Color.DarkGray,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold
    )

    Canvas(modifier = modifier) {
        val leftPadding = 75f
        val rightPadding = 35f
        val topPadding = 40f
        val bottomPadding = 65f

        val chartWidth = size.width - leftPadding - rightPadding
        val chartHeight = size.height - topPadding - bottomPadding

        val targetValues = points.map { it.value.toFloat() }
        val maxVal = (targetValues.maxOrNull() ?: 100f).coerceAtLeast(1f)
        val minVal = targetValues.minOrNull() ?: 0f
        val deltaY = if (maxVal == minVal) 1f else (maxVal - minVal)

        // 1. Горизонтальна сітка осі Y
        val gridLines = 4
        for (i in 0..gridLines) {
            val ratio = i.toFloat() / gridLines
            val y = topPadding + chartHeight * (1 - ratio)
            val valueLabel = (minVal + ratio * deltaY).toInt().toString()

            drawLine(
                color = Color(0xFFE0E0E0),
                start = Offset(leftPadding, y),
                end = Offset(size.width - rightPadding, y),
                strokeWidth = 2f
            )
            drawText(
                textMeasurer,
                valueLabel,
                Offset(15f, y - 15f),
                style = labelStyle
            )
        }

        // 2. Точні координати точок графіка
        val mappedOffsets = points.mapIndexed { index, _ ->
            val xRatio = if (points.size > 1) index.toFloat() / (points.size - 1) else 0.5f
            val yRatio = (targetValues[index] - minVal) / deltaY

            Offset(
                x = leftPadding + xRatio * chartWidth,
                y = topPadding + chartHeight * (1f - yRatio)
            )
        }

        // 3. Виправлені підписи осі X — тепер вони строго по центру під точками
        if (points.size > 1) {
            val step = when {
                points.size <= 7 -> 1
                points.size <= 14 -> 2
                else -> (points.size / 4).coerceAtLeast(1)
            }

            for (i in points.indices) {
                if (i % step == 0 || i == points.lastIndex) {
                    val coords = mappedOffsets[i]
                    val label = points[i].xLabel
                    val textLayout = textMeasurer.measure(label, style = labelStyle)

                    // Центруємо підпис чітко по координаті X поточної точки
                    val textX = coords.x - (textLayout.size.width / 2f)
                    val textY = topPadding + chartHeight + 16f

                    drawText(
                        textMeasurer = textMeasurer,
                        text = label,
                        topLeft = Offset(textX, textY),
                        style = labelStyle
                    )
                }
            }
        } else if (points.size == 1) {
            val label = points[0].xLabel
            val textLayout = textMeasurer.measure(label, style = labelStyle)
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                topLeft = Offset(leftPadding + (chartWidth / 2f) - (textLayout.size.width / 2f), topPadding + chartHeight + 16f),
                style = labelStyle
            )
        }

        // 4. Лінія тренду
        if (mappedOffsets.size > 1) {
            for (i in 0 until mappedOffsets.size - 1) {
                drawLine(
                    color = lineChartColor,
                    start = mappedOffsets[i],
                    end = mappedOffsets[i + 1],
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 5. Маркери точок
        mappedOffsets.forEach { point ->
            drawCircle(color = lineChartColor, radius = 7f, center = point)
            drawCircle(color = Color.White, radius = 3f, center = point)
        }
    }
}