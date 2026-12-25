package com.example.mifi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

internal data class PlaybackModeState(
    val isShuffleEnabled: Boolean,
    val repeatMode: Int,
)

internal fun nextPlaybackMode(current: PlaybackModeState): PlaybackModeState = when {
    current.isShuffleEnabled -> PlaybackModeState(
        isShuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_ALL,
    )
    current.repeatMode == Player.REPEAT_MODE_ALL -> PlaybackModeState(
        isShuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_ONE,
    )
    current.repeatMode == Player.REPEAT_MODE_ONE -> PlaybackModeState(
        isShuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_OFF,
    )
    else -> PlaybackModeState(
        isShuffleEnabled = true,
        repeatMode = Player.REPEAT_MODE_OFF,
    )
}

@Composable
internal fun NowPlayingPlaybackControls(
    isLandscape: Boolean,
    isPlaying: Boolean,
    isShuffleActive: Boolean,
    repeatMode: Int,
    dominantColor: Color,
    onCyclePlaybackMode: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleLyrics: () -> Unit = {},
    isLyricsVisible: Boolean = false,
) {
    val playbackModeActive = isShuffleActive || (repeatMode != Player.REPEAT_MODE_OFF)
    val playbackModeTint = if (playbackModeActive) {
        dominantColor
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val playbackModeIcon = when {
        isShuffleActive -> PlayerIcons.Shuffle
        repeatMode == Player.REPEAT_MODE_ONE -> PlayerIcons.RepeatOne
        else -> PlayerIcons.Repeat
    }
    val playbackModeDescription = when {
        isShuffleActive -> "Modo aleatorio"
        repeatMode == Player.REPEAT_MODE_ONE -> "Repetir canción"
        repeatMode == Player.REPEAT_MODE_ALL -> "Repetir cola"
        else -> "Sin repetir"
    }

    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaybackModeButton(
                size = 48.dp,
                iconSize = 20.dp,
                icon = playbackModeIcon,
                contentDescription = playbackModeDescription,
                tint = playbackModeTint,
                onClick = onCyclePlaybackMode,
            )
            SkipButton(56.dp, 26.dp, PlayerIcons.SkipPrevious, "Canción anterior", dominantColor, onPrevious)
            PlayPauseButton(72.dp, 34.dp, isPlaying, dominantColor, onPlayPause)
            SkipButton(56.dp, 26.dp, PlayerIcons.SkipNext, "Siguiente canción", dominantColor, onNext)
            ActionButton(
                size = 48.dp,
                iconSize = 20.dp,
                icon = PlayerIcons.MusicNote,
                contentDescription = if (isLyricsVisible) "Ocultar letra" else "Mostrar letra",
                tint = if (isLyricsVisible) dominantColor else null,
                onClick = onToggleLyrics,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaybackModeButton(
                size = 44.dp,
                iconSize = 18.dp,
                icon = playbackModeIcon,
                contentDescription = playbackModeDescription,
                tint = playbackModeTint,
                onClick = onCyclePlaybackMode,
            )
            SkipButton(52.dp, 24.dp, PlayerIcons.SkipPrevious, "Canción anterior", dominantColor, onPrevious)
            PlayPauseButton(68.dp, 32.dp, isPlaying, dominantColor, onPlayPause)
            SkipButton(52.dp, 24.dp, PlayerIcons.SkipNext, "Siguiente canción", dominantColor, onNext)
            ActionButton(
                size = 44.dp,
                iconSize = 18.dp,
                icon = PlayerIcons.MusicNote,
                contentDescription = if (isLyricsVisible) "Ocultar letra" else "Mostrar letra",
                tint = if (isLyricsVisible) dominantColor else null,
                onClick = onToggleLyrics,
            )
        }
    }
}

@Composable
internal fun NowPlayingUtilityActions(
    trackActionsEnabled: Boolean,
    onShowQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowTrackDetails: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionButton(
            size = 38.dp,
            iconSize = 18.dp,
            icon = PlayerIcons.Queue,
            contentDescription = "Cola",
            onClick = onShowQueue,
        )
        ActionButton(
            size = 38.dp,
            iconSize = 18.dp,
            icon = PlayerIcons.Add,
            contentDescription = "Añadir a playlist",
            enabled = trackActionsEnabled,
            onClick = onAddToPlaylist,
        )
        ActionButton(
            size = 38.dp,
            iconSize = 18.dp,
            icon = PlayerIcons.Info,
            contentDescription = "Detalles de la pista",
            enabled = trackActionsEnabled,
            onClick = onShowTrackDetails,
        )
    }
}

@Composable
private fun PlaybackModeButton(
    size: Dp,
    iconSize: Dp,
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        elevation = 6.dp,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun SkipButton(
    size: Dp,
    iconSize: Dp,
    icon: ImageVector,
    contentDescription: String,
    dominantColor: Color,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        elevation = 8.dp,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(dominantColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = dominantColor, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun PlayPauseButton(
    size: Dp,
    iconSize: Dp,
    isPlaying: Boolean,
    dominantColor: Color,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier.size(size).shadow(12.dp, CircleShape),
        shape = CircleShape,
        elevation = 12.dp,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(dominantColor.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                tint = if (dominantColor.luminance() > 0.5f) Color.Black else Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun ActionButton(
    size: Dp,
    iconSize: Dp,
    icon: ImageVector,
    contentDescription: String,
    tint: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        elevation = 6.dp,
        onClick = onClick.takeIf { enabled },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = (tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
                    .let { if (enabled) it else it.copy(alpha = 0.38f) },
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
