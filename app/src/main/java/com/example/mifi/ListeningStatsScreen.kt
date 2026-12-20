package com.example.mifi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mifi.ui.theme.MiFiTheme

@Composable
fun ListeningStatsScreen(
    songs: List<Song>,
    onBack: () -> Unit,
) {
    LaunchedEffect(songs) {
        ListeningStatsManager.loadStats(songs)
    }

    val stats by ListeningStatsManager.stats.collectAsState()
    val totalPlayTimeMinutes = stats.totalPlayTimeMinutes
    val totalPlaysCount = stats.totalPlaysCount
    val topSongs = stats.topSongs
    val topArtists = stats.topArtists

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Text(
                "MiFi Wrapped · Estadísticas",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Resumen de Tiempo y Reproducciones
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text("Tiempo Escuchado", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(8.dp))
                        val hours = (totalPlayTimeMinutes / 60.0)
                        val timeStr = if (totalPlayTimeMinutes >= 60L) {
                            "%.1f hrs".format(hours)
                        } else {
                            "$totalPlayTimeMinutes min"
                        }
                        Text(timeStr, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text("Reproducciones", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            totalPlaysCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Top Canciones
            if (topSongs.isNotEmpty()) {
                Text(
                    "Top Canciones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        topSongs.forEachIndexed { index, item ->
                            ListItem(
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "#${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                                content = { Text(item.name, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(item.subtitle, maxLines = 1) },
                                trailingContent = {
                                    Text(
                                        "${item.count} reproducciones",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Top Artistas
            if (topArtists.isNotEmpty()) {
                Text(
                    "Top Artistas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        topArtists.forEachIndexed { index, item ->
                            ListItem(
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "#${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                },
                                content = { Text(item.name, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(item.subtitle, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            if (totalPlaysCount == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Escucha música en MiFi para generar tus estadísticas personalizadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview(name = "Listening Stats Screen Preview", showBackground = true)
@Composable
fun ListeningStatsScreenPreview() {
    MiFiTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize()) {
            ListeningStatsScreen(songs = emptyList()) {}
        }
    }
}
