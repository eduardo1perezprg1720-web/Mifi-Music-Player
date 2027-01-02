package com.example.mifi

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import com.example.mifi.ui.theme.MiFiTheme
import kotlin.math.abs

@Composable
fun NowPlayingBar(
    controller: MediaController?,
    onOpen: () -> Unit,
    selectedTab: LibraryTab = LibraryTab.CANCIONES,
    onTabSelected: (LibraryTab) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    onToggleSearch: () -> Unit = {},
) {
    val ui = controller?.let { rememberPlayerUiState(it) }

    NowPlayingBarContent(
        mediaItem = ui?.mediaItem,
        art = ui?.art,
        isPlaying = ui?.isPlaying ?: false,
        positionMs = ui?.positionMs ?: 0L,
        onOpen = onOpen,
        onSeekToPrevious = { controller?.seekToPrevious() },
        onPlayPause = {
            if (ui?.isPlaying == true) controller.pause() else controller?.play()
        },
        onSeekToNext = { controller?.seekToNext() },
        selectedTab = selectedTab,
        onTabSelected = onTabSelected,
        onCreatePlaylist = onCreatePlaylist,
        onToggleSearch = onToggleSearch,
    )
}

@Composable
fun NowPlayingBarContent(
    mediaItem: MediaItem?,
    art: ImageBitmap?,
    isPlaying: Boolean,
    positionMs: Long = 0L,
    onOpen: () -> Unit,
    onSeekToPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekToNext: () -> Unit,
    selectedTab: LibraryTab = LibraryTab.CANCIONES,
    onTabSelected: (LibraryTab) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    onToggleSearch: () -> Unit = {},
) {
    val colorScheme = MaterialTheme.colorScheme
    val textColor = colorScheme.onSurface
    val textSubColor = colorScheme.onSurfaceVariant
    val iconColor = colorScheme.onSurface
    val artworkBg = colorScheme.surfaceVariant

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val isTablet = maxWidth >= 600.dp
        val barMaxWidth = if (isTablet) 820.dp else maxWidth
        Column(
            modifier = Modifier.widthIn(max = barMaxWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
                if (mediaItem != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxSize(),
                            shape = CircleShape,
                            elevation = 10.dp,
                            contentModifier = Modifier
                                .pointerInput(Unit) {
                                    var offsetX = 0f
                                    var offsetY = 0f
                                    detectDragGestures(
                                        onDragStart = {
                                            offsetX = 0f
                                            offsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            offsetX += dragAmount.x
                                            offsetY += dragAmount.y
                                        },
                                        onDragEnd = {
                                            if ((offsetY < -30f) && (abs(offsetY) > abs(offsetX))) {
                                                onOpen()
                                            } else if ((offsetX < -50f) && (abs(offsetX) > abs(offsetY))) {
                                                onSeekToNext()
                                            } else if ((offsetX > 50f) && (abs(offsetX) > abs(offsetY))) {
                                                onSeekToPrevious()
                                            }
                                        },
                                    )
                                }
                                .clickable(onClick = onOpen),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(artworkBg)
                                        .border(
                                            width = 0.5.dp,
                                            color = colorScheme.outline.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(14.dp),
                                        ),
                                ) {
                                    art?.let {
                                        Image(
                                            bitmap = it,
                                            contentDescription = "Carátula",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        mediaItem.mediaMetadata.title?.toString().orEmpty(),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = textColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "${mediaItem.mediaMetadata.artist?.toString().orEmpty()} · ${formatTime(positionMs)}",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSubColor,
                                    )
                                }
                                IconButton(
                                    onClick = onPlayPause,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                                        contentDescription = if (isPlaying) "Pausa" else "Reproducir",
                                        tint = if (isPlaying) colorScheme.primary else iconColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            LibraryTabRow(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
                onClose = {},
            )
        }
    }
}

@Preview(name = "Con Canción (Oscuro)", showBackground = true)
@Composable
fun NowPlayingBarPreview() {
    MiFiTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            val sampleSong = Song(
                1L,
                "A.D.O. - Live",
                "El Tri",
                "El Tri Unplugged",
                231000L,
                null,
                android.net.Uri.EMPTY,
            ).toMediaItem()

            NowPlayingBarContent(
                mediaItem = sampleSong,
                art = null,
                isPlaying = false,
                positionMs = 75000L,
                selectedTab = LibraryTab.PLAYLIST,
                onOpen = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {},
                onCreatePlaylist = {},
            )
        }
    }
}

@Preview(name = "Con Canción (Claro)", showBackground = true)
@Composable
fun NowPlayingBarLightPreview() {
    MiFiTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            val sampleSong = Song(
                1L,
                "A.D.O. - Live",
                "El Tri",
                "El Tri Unplugged",
                231000L,
                null,
                android.net.Uri.EMPTY,
            ).toMediaItem()

            NowPlayingBarContent(
                mediaItem = sampleSong,
                art = null,
                isPlaying = true,
                positionMs = 120000L,
                selectedTab = LibraryTab.CANCIONES,
                onOpen = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {},
            )
        }
    }
}

@Preview(name = "Sin Canción", showBackground = true)
@Composable
fun NowPlayingBarEmptyPreview() {
    MiFiTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(16.dp),
        ) {
            NowPlayingBarContent(
                mediaItem = null,
                art = null,
                isPlaying = false,
                positionMs = 0L,
                selectedTab = LibraryTab.PLAYLIST,
                onOpen = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {},
                onCreatePlaylist = {},
            )
        }
    }
}
