package org.hataplus.project.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.hataplus.project.domain.TelemetryRepository
import org.hataplus.project.models.EspDeviceData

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
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // 1. Поточні показники
            CurrentStatsRow(currentData)

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Вибір періоду
            PeriodSelector(
                selectedPeriod = selectedPeriod,
                onPeriodSelected = { viewModel.changePeriod(it) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Графік
            when (val state = uiState) {
                is AnalyticsUiState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                is AnalyticsUiState.Success -> {
                    DeviceChart(state.history)
                }
                is AnalyticsUiState.Error -> {
                    Text(text = state.message, color = Color.Red)
                }
            }
        }
    }
}

@Composable
fun CurrentStatsRow(currentData: EspDeviceData?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem(
                label = "Температура",
                value = "${currentData?.temperature?.toInt() ?: "--"}°C",
                icon = "🌡️"
            )
            StatItem(
                label = "Вологість",
                value = "${currentData?.humidity?.toInt() ?: "--"}%",
                icon = "💧"
            )
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, icon: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = icon, fontSize = 32.sp)
        Text(text = value, style = MaterialTheme.typography.headlineMedium)
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PeriodSelector(
    selectedPeriod: String,
    onPeriodSelected: (String) -> Unit
) {
    val periods = listOf(
        "day" to "День",
        "week" to "Тиждень",
        "month" to "Місяць",
        "year" to "Рік"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        periods.forEach { (key, label) ->
            FilterChip(
                selected = selectedPeriod == key,
                onClick = { onPeriodSelected(key) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
fun DeviceChart(history: List<EspDeviceData>) {
    // TODO: Повноцінний графік (MPAndroidChart / Canvas / Vico / Charts тощо)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (history.isEmpty()) {
                Text("Немає даних для графіка")
            } else {
                Text("Графік (${history.size} записів)\n\n(Тут буде Vico / Canvas)")
                // Приклад: можна використовувати com.patrykandpatrick.vico.compose
            }
        }
    }
}

