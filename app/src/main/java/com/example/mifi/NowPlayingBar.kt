package com.example.mifi

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import com.example.mifi.ui.theme.MiFiTheme

@Composable
fun NowPlayingBar(
    controller: MediaController?,
    onOpen: () -> Unit,
    selectedTab: LibraryTab = LibraryTab.CANCIONES,
    onTabSelected: (LibraryTab) -> Unit = {},
    onToggleSearch: () -> Unit = {}
) {
    val ui = controller?.let { rememberPlayerUiState(it) }

    NowPlayingBarContent(
        mediaItem = ui?.mediaItem,
        art = ui?.art,
        positionMs = ui?.positionMs ?: 0L,
        durationMs = ui?.durationMs ?: 0L,
        isPlaying = ui?.isPlaying ?: false,
        onOpen = onOpen,
        onSeekToPrevious = { controller?.seekToPrevious() },
        onPlayPause = {
            if (ui?.isPlaying == true) controller?.pause() else controller?.play()
        },
        onSeekToNext = { controller?.seekToNext() },
        selectedTab = selectedTab,
        onTabSelected = onTabSelected,
        onToggleSearch = onToggleSearch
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
    onSeekToNext: () -> Unit,
    selectedTab: LibraryTab = LibraryTab.CANCIONES,
    onTabSelected: (LibraryTab) -> Unit = {},
    onToggleSearch: () -> Unit = {}
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val currentTabIcon = when (selectedTab) {
        LibraryTab.CANCIONES -> PlayerIcons.MusicNote
        LibraryTab.ALBUMES -> PlayerIcons.Album
        LibraryTab.ARTISTAS -> PlayerIcons.Artist
        LibraryTab.CARPETAS -> PlayerIcons.Folder
        LibraryTab.FAVORITOS -> PlayerIcons.Favorite
        LibraryTab.PLAYLIST -> PlayerIcons.Queue
        LibraryTab.HISTORIAL -> PlayerIcons.History
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = menuExpanded,
            enter = fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150))
        ) {
            LibraryTabRow(
                selectedTab = selectedTab,
                onTabSelected = { tab ->
                    onTabSelected(tab)
                    menuExpanded = false
                },
                onClose = { menuExpanded = false }
            )
        }

        AnimatedVisibility(
            visible = !menuExpanded,
            enter = fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.95f),
            exit = fadeOut(animationSpec = tween(150))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Botón circular izquierdo (Al pulsar la nota musical abre el menú)
                Surface(
                    onClick = { menuExpanded = true },
                    shape = CircleShape,
                    color = Color(0x551E1E22),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = currentTabIcon,
                            contentDescription = "Menú",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                if (mediaItem != null) {
                    Spacer(Modifier.width(4.dp))
                    // SI HAY CANCIÓN: Muestra la cápsula de reproducción llenando el espacio central
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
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
                                        if (offsetY < -30f && kotlin.math.abs(offsetY) > kotlin.math.abs(offsetX)) {
                                            onOpen()
                                        } else if (offsetX < -50f && kotlin.math.abs(offsetX) > kotlin.math.abs(offsetY)) {
                                            onSeekToNext()
                                        } else if (offsetX > 50f && kotlin.math.abs(offsetX) > kotlin.math.abs(offsetY)) {
                                            onSeekToPrevious()
                                        }
                                    }
                                )
                            }
                            .clickable(onClick = onOpen),
                        shape = CircleShape,
                        color = Color(0x551E1E22),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF2C2C32))
                            ) {
                                art?.let {
                                    Image(
                                        bitmap = it,
                                        contentDescription = "Carátula",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    mediaItem.mediaMetadata.title?.toString().orEmpty(),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    mediaItem.mediaMetadata.artist?.toString().orEmpty(),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                            IconButton(
                                onClick = onPlayPause,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                                    contentDescription = if (isPlaying) "Pausa" else "Reproducir",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                } else {
                    // SI NO HAY REPRODUCCIÓN: Deja el espacio central vacío
                    Spacer(Modifier.weight(1f))
                }

                // Botón circular derecho de búsqueda
                Surface(
                    onClick = onToggleSearch,
                    shape = CircleShape,
                    color = Color(0x551E1E22),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = PlayerIcons.Search,
                            contentDescription = "Buscar",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Con Canción Carga", showBackground = true)
@Composable
fun NowPlayingBarPreview() {
    MiFiTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(16.dp)
        ) {
            val sampleSong = Song(
                1L,
                "A.D.O. - Live",
                "El Tri",
                "El Tri Unplugged",
                231000L,
                null,
                android.net.Uri.EMPTY
            ).toMediaItem()

            NowPlayingBarContent(
                mediaItem = sampleSong,
                art = null,
                positionMs = 125000L,
                durationMs = 231000L,
                isPlaying = false,
                onOpen = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {}
            )
        }
    }
}

@Preview(name = "Sin Canción Carga", showBackground = true)
@Composable
fun NowPlayingBarEmptyPreview() {
    MiFiTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(16.dp)
        ) {
            NowPlayingBarContent(
                mediaItem = null,
                art = null,
                positionMs = 0L,
                durationMs = 0L,
                isPlaying = false,
                onOpen = {},
                onSeekToPrevious = {},
                onPlayPause = {},
                onSeekToNext = {}
            )
        }
    }
}
