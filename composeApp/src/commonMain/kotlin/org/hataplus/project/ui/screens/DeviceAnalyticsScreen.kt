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
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.hataplus.project.models.TelemetryResponse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAnalyticsScreen(
    macAddress: String,
    // Змінено на TelemetryResponse, оскільки саме він містить історичні точки (type, value, time)
    historyData: List<TelemetryResponse>,
    selectedPeriod: String,
    onPeriodSelected: (String) -> Unit,
    onBackClick: () -> Unit
) {
    // Стан для вкладок: 0 - Температура, 1 - Вологість
    var selectedDataType by remember { mutableStateOf(0) }

    // Фільтруємо історію відповідно до обраної вкладки за полем type
    val filteredData = remember(historyData, selectedDataType) {
        val targetType = if (selectedDataType == 0) "temperature" else "humidity"
        historyData.filter { it.type.lowercase() == targetType }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Аналітика пристрою", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Вивід ідентифікатора пристрою
            Text(
                text = "MAC: $macAddress",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Блок кнопок вибору періоду
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val periods = listOf("D", "W", "M", "Y")
                periods.forEach { period ->
                    val isSelected = selectedPeriod == period
                    Button(
                        onClick = { onPeriodSelected(period) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(text = period, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Перемикач типу відображуваних даних
            TabRow(
                selectedTabIndex = selectedDataType,
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedDataType == 0,
                    onClick = { selectedDataType = 0 },
                    text = { Text("Температура (°C)") }
                )
                Tab(
                    selected = selectedDataType == 1,
                    onClick = { selectedDataType = 1 },
                    text = { Text("Вологість (%)") }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Область графіка
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                if (filteredData.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Немає даних за цей період",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    SimpleAnalyticsChart(
                        dataList = filteredData,
                        isTemperature = selectedDataType == 0
                    )
                }
            }
        }
    }
}

@Composable
fun SimpleAnalyticsChart(
    dataList: List<TelemetryResponse>,
    isTemperature: Boolean
) {
    val textMeasurer = rememberTextMeasurer()

    val lineChartColor = if (isTemperature) Color(0xFFFF5722) else Color(0xFF2196F3)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium
    )

    // Тепер беремо поля безпосередньо з вашої моделі TelemetryResponse (value та time)
    val points = dataList.map { it.value.toFloat() }
    val timeLabels = dataList.map { data ->
        try {
            // Парсимо ISO рядок з поля data.time
            val instant = Instant.parse(data.time)
            val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())

            val hourStr = localDateTime.hour.toString().padStart(2, '0')
            val minuteStr = localDateTime.minute.toString().padStart(2, '0')
            "$hourStr:$minuteStr"
        } catch (e: Exception) {
            ""
        }
    }

    val minVal = (points.minOrNull() ?: 0f) - 2f
    val maxVal = (points.maxOrNull() ?: 100f) + 2f
    val valDelta = if (maxVal - minVal == 0f) 1f else maxVal - minVal

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val leftPadding = 80f
        val rightPadding = 30f
        val topPadding = 30f
        val bottomPadding = 60f

        val chartWidth = size.width - leftPadding - rightPadding
        val chartHeight = size.height - topPadding - bottomPadding

        // 1. Горизонтальна сітка (Y)
        val gridLines = 4
        for (i in 0..gridLines) {
            val yRatio = i.toFloat() / gridLines
            val y = topPadding + chartHeight * (1 - yRatio)
            val valueLabel = (minVal + valDelta * yRatio).toInt().toString() + (if (isTemperature) "°C" else "%")

            drawLine(
                color = gridColor,
                start = Offset(leftPadding, y),
                end = Offset(size.width - rightPadding, y),
                strokeWidth = 2f
            )

            val measuredValue = textMeasurer.measure(valueLabel, style = labelStyle)
            drawText(
                textMeasurer = textMeasurer,
                text = valueLabel,
                topLeft = Offset(leftPadding - measuredValue.size.width - 10f, y - (measuredValue.size.height / 2f)),
                style = labelStyle
            )
        }

        // 2. Розрахунок точок
        val pathPoints = mutableListOf<Offset>()
        if (points.size > 1) {
            points.forEachIndexed { index, value ->
                val xRatio = index.toFloat() / (points.size - 1)
                val yRatio = (value - minVal) / valDelta

                val x = leftPadding + xRatio * chartWidth
                val y = topPadding + chartHeight * (1 - yRatio)

                pathPoints.add(Offset(x, y))
            }
        } else if (points.size == 1) {
            val yRatio = (points[0] - minVal) / valDelta
            pathPoints.add(Offset(leftPadding + chartWidth / 2f, topPadding + chartHeight * (1 - yRatio)))
        }

        // 3. Вертикальна сітка (X) та мітки часу
        if (timeLabels.size > 1) {
            val step = (timeLabels.size / 4).coerceAtLeast(1)
            for (index in timeLabels.indices step step) {
                val xRatio = index.toFloat() / (timeLabels.size - 1)
                val x = leftPadding + xRatio * chartWidth

                drawLine(
                    color = gridColor,
                    start = Offset(x, topPadding),
                    end = Offset(x, topPadding + chartHeight),
                    strokeWidth = 2f
                )

                val label = timeLabels[index]
                val measuredText = textMeasurer.measure(label, style = labelStyle)
                drawText(
                    textMeasurer = textMeasurer,
                    text = label,
                    topLeft = Offset(x - (measuredText.size.width / 2f), topPadding + chartHeight + 12f),
                    style = labelStyle
                )
            }
        } else {
            val labelStart = "Раніше"
            val labelEnd = "Зараз"

            drawText(textMeasurer, labelStart, Offset(leftPadding, topPadding + chartHeight + 12f), labelStyle)
            val measuredEnd = textMeasurer.measure(labelEnd, style = labelStyle)
            drawText(
                textMeasurer,
                labelEnd,
                Offset(size.width - rightPadding - measuredEnd.size.width, topPadding + chartHeight + 12f),
                labelStyle
            )
        }

        // 4. Малювання тренду
        if (pathPoints.size > 1) {
            for (i in 0 until pathPoints.size - 1) {
                drawLine(
                    color = lineChartColor,
                    start = pathPoints[i],
                    end = pathPoints[i + 1],
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 5. Маркери точок
        pathPoints.forEach { point ->
            drawCircle(color = lineChartColor, radius = 8f, center = point)
            drawCircle(color = Color.White, radius = 4f, center = point)
        }
    }
}