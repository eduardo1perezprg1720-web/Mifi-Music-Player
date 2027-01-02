package com.example.mifi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.tooling.preview.Preview
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.example.mifi.ui.theme.MiFiTheme

data class QueueEntry(val index: Int, val item: MediaItem)

internal fun buildQueue(controller: MediaController): List<QueueEntry> {
    val timeline = controller.currentTimeline
    if (timeline.isEmpty) return emptyList()
    val result = mutableListOf<QueueEntry>()
    var index = timeline.getNextWindowIndex(
        controller.currentMediaItemIndex,
        Player.REPEAT_MODE_OFF,
        controller.shuffleModeEnabled,
    )
    while (index != C.INDEX_UNSET) {
        result += QueueEntry(index, controller.getMediaItemAt(index))
        index = timeline.getNextWindowIndex(
            index, Player.REPEAT_MODE_OFF, controller.shuffleModeEnabled,
        )
    }
    return result
}

@Composable
fun QueueScreen(
    controller: MediaController,
    ui: PlayerUiState,
    dominantColor: Color,
    onDismiss: () -> Unit
) {
    val queue = remember(ui.revision) { buildQueue(controller) }
    QueueScreenContent(
        mediaItem = ui.mediaItem,
        art = ui.art,
        queue = queue,
        dominantColor = dominantColor,
        onDismiss = onDismiss,
        onItemClick = { index ->
            controller.seekToDefaultPosition(index)
            controller.play()
            onDismiss()
        },
    ) { index ->
        controller.removeMediaItem(index)
    }
}

@Composable
fun QueueScreenContent(
    mediaItem: MediaItem?,
    art: androidx.compose.ui.graphics.ImageBitmap?,
    queue: List<QueueEntry>,
    dominantColor: Color,
    onDismiss: () -> Unit,
    onItemClick: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        QueuePanel(
            mediaItem = mediaItem,
            art = art,
            queue = queue,
            dominantColor = dominantColor,
            onDismiss = onDismiss,
            onItemClick = onItemClick,
            onRemoveItem = onRemoveItem,
        )
    }
}

@Composable
fun QueuePanel(
    mediaItem: MediaItem?,
    art: androidx.compose.ui.graphics.ImageBitmap?,
    queue: List<QueueEntry>,
    dominantColor: Color,
    onDismiss: () -> Unit,
    onItemClick: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    val themeMode by ThemeManager.mode.collectAsState()
    if (themeMode == ThemeMode.TIDAL) {
        TidalQueuePanel(
            mediaItem = mediaItem,
            art = art,
            queue = queue,
            onDismiss = onDismiss,
            onItemClick = onItemClick,
            onRemoveItem = onRemoveItem,
        )
        return
    }

    val colorScheme = MaterialTheme.colorScheme
    val isAlbumArtTheme = themeMode == ThemeMode.ALBUM_ART
    val isDarkTheme = colorScheme.background.luminance() < 0.5f
    val albumArtBackground = rememberAlbumArtBackground(dominantColor)
    val topBackground = if (isAlbumArtTheme) albumArtBackground else colorScheme.background
    val panelTextColor = colorScheme.onBackground
    val panelMutedTextColor = colorScheme.onSurfaceVariant
    val sectionTextColor = if (isDarkTheme) {
        Color.White
    } else {
        colorScheme.onSurface
    }
    val cardColor = if (isDarkTheme) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceContainerLow
    }
    val cardBorderColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.12f)
    } else {
        colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                topBackground,
                                colorScheme.background,
                                colorScheme.background,
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            PlayerIcons.Back,
                            contentDescription = "Cerrar",
                            tint = panelTextColor,
                        )
                    }
                    Text(
                        "Cola de reproducción",
                        style = MaterialTheme.typography.titleMedium,
                        color = panelTextColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = cardBorderColor)
                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            "Reproduciendo ahora",
                            style = MaterialTheme.typography.labelLarge,
                            color = sectionTextColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(6.dp, RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, cardBorderColor),
                        ) {
                            ListItem(
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colorScheme.surfaceContainerHighest)
                                    ) {
                                        art?.let {
                                            Image(
                                                bitmap = it,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                },
                                content = {
                                    Text(
                                        mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = panelTextColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        mediaItem?.mediaMetadata?.artist?.toString().orEmpty(),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = panelMutedTextColor
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "A continuación · ${queue.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = sectionTextColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (queue.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No hay más canciones en la cola.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = panelMutedTextColor
                                )
                            }
                        }
                    }
                    items(queue, key = { it.index }) { (index, item) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onItemClick(index) },
                            shape = RoundedCornerShape(12.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, cardBorderColor),
                        ) {
                            ListItem(
                                content = {
                                    Text(
                                        item.mediaMetadata.title?.toString().orEmpty(),
                                        maxLines = 1,
                                        color = panelTextColor,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        item.mediaMetadata.artist?.toString().orEmpty(),
                                        maxLines = 1,
                                        color = panelMutedTextColor,
                                    )
                                },
                                trailingContent = {
                                    IconButton(onClick = { onRemoveItem(index) }) {
                                        Icon(
                                            PlayerIcons.Close,
                                            contentDescription = "Quitar de la cola",
                                            tint = panelMutedTextColor,
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TidalQueuePanel(
    mediaItem: MediaItem?,
    art: androidx.compose.ui.graphics.ImageBitmap?,
    queue: List<QueueEntry>,
    onDismiss: () -> Unit,
    onItemClick: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        PlayerIcons.Back,
                        contentDescription = "Cerrar",
                        tint = Color.White,
                    )
                }
                Text(
                    "Cola de reproducción",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        "REPRODUCIENDO AHORA",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF00FFFF),
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    ) {
                        ListItem(
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                ) {
                                    art?.let {
                                        Image(
                                            bitmap = it,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            },
                            content = {
                                Text(
                                    mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                                    maxLines = 1,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            },
                            supportingContent = {
                                Text(
                                    mediaItem?.mediaMetadata?.artist?.toString().orEmpty(),
                                    maxLines = 1,
                                    color = Color.White.copy(alpha = 0.70f),
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "A continuación · ${queue.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF00FFFF),
                    )
                    Spacer(Modifier.height(6.dp))
                }

                if (queue.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "No hay más canciones en la cola.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.70f),
                            )
                        }
                    }
                }

                items(queue, key = { it.index }) { (index, item) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    ) {
                        ListItem(
                            modifier = Modifier
                                .clickable { onItemClick(index) },
                            content = {
                                Text(
                                    item.mediaMetadata.title?.toString().orEmpty(),
                                    maxLines = 1,
                                    color = Color.White,
                                )
                            },
                            supportingContent = {
                                Text(
                                    item.mediaMetadata.artist?.toString().orEmpty(),
                                    maxLines = 1,
                                    color = Color.White.copy(alpha = 0.60f),
                                )
                            },
                            trailingContent = {
                                IconButton(onClick = { onRemoveItem(index) }) {
                                    Icon(
                                        PlayerIcons.Close,
                                        contentDescription = "Quitar de la cola",
                                        tint = Color.White.copy(alpha = 0.75f),
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun QueueScreenPreview() {
    MiFiTheme {
        val sampleSong1 = Song(1L, "Bohemian Rhapsody", "Queen", "A Night at the Opera", 354000L, null, android.net.Uri.EMPTY).toMediaItem()
        val sampleSong2 = Song(2L, "Stairway to Heaven", "Led Zeppelin", "Led Zeppelin IV", 482000L, null, android.net.Uri.EMPTY).toMediaItem()
        val sampleSong3 = Song(3L, "Hotel California", "Eagles", "Hotel California", 391000L, null, android.net.Uri.EMPTY).toMediaItem()
        val sampleQueue = listOf(
            QueueEntry(0, sampleSong2),
            QueueEntry(1, sampleSong3)
        )
        QueueScreenContent(
            mediaItem = sampleSong1,
            art = null,
            queue = sampleQueue,
            dominantColor = MaterialTheme.colorScheme.primary,
            onDismiss = {},
            onItemClick = {},
        ) {}
    }
}
