package com.example.mifi

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.tooling.preview.Preview
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.example.mifi.ui.theme.MiFiTheme

data class QueueEntry(val index: Int, val item: MediaItem)

private fun buildQueue(controller: MediaController): List<QueueEntry> {
    val timeline = controller.currentTimeline
    if (timeline.isEmpty) return emptyList()
    val result = mutableListOf<QueueEntry>()
    var index = timeline.getNextWindowIndex(
        controller.currentMediaItemIndex,
        Player.REPEAT_MODE_OFF,
        controller.shuffleModeEnabled
    )
    while (index != C.INDEX_UNSET) {
        result += QueueEntry(index, controller.getMediaItemAt(index))
        index = timeline.getNextWindowIndex(
            index, Player.REPEAT_MODE_OFF, controller.shuffleModeEnabled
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
        onRemoveItem = { index ->
            controller.removeMediaItem(index)
        }
    )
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
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                art?.let { backgroundImage ->
                    Image(
                        bitmap = backgroundImage,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .let {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.blur(60.dp) else it
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                MaterialTheme.colorScheme.background.copy(
                                    alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.55f else 0.85f
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(PlayerIcons.Back, contentDescription = "Cerrar")
                        }
                        Text(
                            "Cola de reproducción",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item {
                            Text(
                                "Reproduciendo ahora",
                                style = MaterialTheme.typography.labelLarge,
                                color = dominantColor
                            )
                            Spacer(Modifier.height(4.dp))
                            ListItem(
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                                headlineContent = {
                                    Text(
                                        mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        mediaItem?.mediaMetadata?.artist?.toString().orEmpty(),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "A continuación · ${queue.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = dominantColor
                            )
                            Spacer(Modifier.height(4.dp))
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        items(queue, key = { it.index }) { entry ->
                            ListItem(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onItemClick(entry.index)
                                    },
                                headlineContent = {
                                    Text(entry.item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1)
                                },
                                supportingContent = {
                                    Text(entry.item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                trailingContent = {
                                    IconButton(onClick = { onRemoveItem(entry.index) }) {
                                        Icon(PlayerIcons.Close, contentDescription = "Quitar de la cola")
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
            onRemoveItem = {}
        )
    }
}
