package org.hataplus.project.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.hataplus.project.models.RoomDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    rooms: List<RoomDto>,
    onRoomClick: (RoomDto) -> Unit,
    onAddRoomClick: () -> Unit,
    // Додаємо нові параметри з дефолтними значеннями, щоб нічого не зламати:
    userRole: String = "GUEST",
    canManageHome: Boolean = false,
    onAddGuestClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("HataPlus") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Text(
                text = "Кімнати",
                style = MaterialTheme.typography.headlineMedium, // В M3 немає h5, використовуємо headlineMedium
                modifier = Modifier.padding(16.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Виправлено передачу списку
                items(rooms) { room ->
                    Card(
                        modifier = Modifier
                            .padding(8.dp)
                            .aspectRatio(1.5f)
                            .clickable { onRoomClick(room) },
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = room.name,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (canManageHome) {
                    item {
                        // Кнопка "+ Додати" адаптована під Material 3
                        Card(
                            modifier = Modifier
                                .padding(8.dp)
                                .aspectRatio(1.5f)
                                .clickable { onAddRoomClick() },
                            colors = CardDefaults.cardColors(
                                containerColor = Color.LightGray
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ Додати",
                                    color = Color.DarkGray
                                )
                            }
                        }
                    }
                }

                // Тимчасово закоментуй, якщо ще не створив цей компонент
                // NotificationSection()
            }
        }
    }
}
