package com.example.mifi

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import com.example.mifi.ui.theme.MiFiTheme

@Composable
fun NowPlayingBar(controller: MediaController, onOpen: () -> Unit) {
    val ui = rememberPlayerUiState(controller)

    NowPlayingBarContent(
        mediaItem = ui.mediaItem,
        art = ui.art,
        positionMs = ui.positionMs,
        durationMs = ui.durationMs,
        isPlaying = ui.isPlaying,
        onOpen = onOpen,
        onSeekToPrevious = { controller.seekToPrevious() },
        onPlayPause = { if (ui.isPlaying) controller.pause() else controller.play() },
        onSeekToNext = { controller.seekToNext() }
    )
}

@Composable
fun NowPlayingBarContent(
    mediaItem: MediaItem?,
    art: ImageBitmap?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onSeekToPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekToNext: () -> Unit
) {
    val item = mediaItem ?: return // sin canción cargada, no se muestra nada

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        if (dragAmount < -15f) {
                            onOpen()
                        }
                    }
                )
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
                .clickable(onClick = onOpen),
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onOpen)
                ) {
                    art?.let {
                        Image(
                            bitmap = it,
                            contentDescription = "Abrir reproductor",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpen)
                ) {
                    Text(
                        item.mediaMetadata.title?.toString().orEmpty(),
                        maxLines = 1,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "${item.mediaMetadata.artist?.toString().orEmpty()} · " +
                                "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onSeekToPrevious) {
                    Icon(
                        PlayerIcons.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                        contentDescription = if (isPlaying) "Pausa" else "Reproducir",
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onSeekToNext) {
                    Icon(
                        PlayerIcons.SkipNext,
                        contentDescription = "Siguiente",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun NowPlayingBarPreview() {
    MiFiTheme {
        val sampleSong = Song(1L, "Bohemian Rhapsody", "Queen", "A Night at the Opera", 354000L, null, android.net.Uri.EMPTY).toMediaItem()
        NowPlayingBarContent(
            mediaItem = sampleSong,
            art = null,
            positionMs = 125000L,
            durationMs = 354000L,
            isPlaying = true,
            onOpen = {},
            onSeekToPrevious = {},
            onPlayPause = {},
            onSeekToNext = {}
        )
    }
}
