package com.example.mifi

import android.content.ContentUris
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@Stable
class PlayerUiState(controller: MediaController? = null) {
    var mediaItem by mutableStateOf<MediaItem?>(controller?.currentMediaItem)
    var isPlaying by mutableStateOf(controller?.isPlaying == true)
    var durationMs by mutableLongStateOf(0L)
    var positionMs by mutableLongStateOf(0L)
    var art by mutableStateOf<ImageBitmap?>(null)
    var shuffle by mutableStateOf(controller?.shuffleModeEnabled == true)
    var repeatMode by mutableIntStateOf(controller?.repeatMode ?: 0)
    var revision by mutableIntStateOf(0) // cambia con cada evento; refresca la cola
}

@Composable
fun rememberPlayerUiState(controller: MediaController): PlayerUiState {
    val context = LocalContext.current
    val state = remember(controller) { PlayerUiState(controller) }

    DisposableEffect(controller) {
        fun sync() {
            state.mediaItem = controller.currentMediaItem
            state.isPlaying = controller.isPlaying
            state.durationMs = controller.duration.coerceAtLeast(0L)
            state.shuffle = controller.shuffleModeEnabled
            state.repeatMode = controller.repeatMode
            state.revision++
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = sync()
        }
        sync()
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    LaunchedEffect(controller) {
        while (true) {
            state.positionMs = controller.currentPosition
            delay(500.milliseconds)
        }
    }

    LaunchedEffect(state.mediaItem?.mediaId) {
        val id = state.mediaItem?.mediaId?.toLongOrNull()
        state.art = if (id == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
                context.contentResolver.loadThumbnail(uri, Size(1024, 1024), null)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    return state
}
