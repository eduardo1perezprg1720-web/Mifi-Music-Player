package com.example.mifi

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Stable
class LibraryPlaybackState internal constructor(
    private val context: Context,
    val audioPermission: String,
    initialPermissionGranted: Boolean,
) {
    var songs by mutableStateOf<List<Song>>(emptyList())
        internal set
    var controller by mutableStateOf<MediaController?>(null)
        internal set
    var currentPlayingId by mutableStateOf<Long?>(null)
        internal set
    var hasAudioPermission by mutableStateOf(initialPermissionGranted)

    suspend fun reloadSongs() {
        songs = MusicRepository(context).loadSongs()
    }

    fun refreshCurrentMediaItem() {
        val player = controller ?: return
        val currentId = player.currentMediaItem?.mediaId ?: return
        val song = songs.firstOrNull { [id] -> id.toString() == currentId } ?: return
        val index = player.currentMediaItemIndex
        if (index == C.INDEX_UNSET) return

        val positionMs = player.currentPosition
        player.replaceMediaItem(index, song.toMediaItem())
        player.seekTo(index, positionMs)
    }

    fun playSongs(list: List<Song>, index: Int, originName: String = "Música") {
        PlaybackInfo.origin.value = originName.ifBlank { "Música" }
        controller?.let { player ->
            player.setMediaItems(list.map { it.toMediaItem() }, index, 0L)
            player.prepare()
            player.play()
        }
    }

    fun addNext(song: Song) {
        controller?.let { player ->
            if (player.mediaItemCount == 0) {
                player.setMediaItem(song.toMediaItem())
                player.prepare()
                player.play()
            } else {
                val index = if (player.currentMediaItemIndex == C.INDEX_UNSET) 0
                else player.currentMediaItemIndex + 1
                player.addMediaItem(index.coerceAtMost(player.mediaItemCount), song.toMediaItem())
            }
        }
    }

    fun addToEnd(song: Song) {
        controller?.let { player ->
            if (player.mediaItemCount == 0) {
                player.setMediaItem(song.toMediaItem())
                player.prepare()
                player.play()
            } else {
                player.addMediaItem(song.toMediaItem())
            }
        }
    }
}

@Composable
fun rememberLibraryPlaybackState(isInspection: Boolean): LibraryPlaybackState {
    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val initialPermissionGranted = isInspection ||
        (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    val state = remember(context, isInspection) {
        LibraryPlaybackState(context.applicationContext, audioPermission, initialPermissionGranted)
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val scope = rememberCoroutineScope()

    DisposableEffect(context, isInspection) {
        if (isInspection) {
            onDispose {}
        } else {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                { state.controller = runCatching { future.get() }.getOrNull() },
                ContextCompat.getMainExecutor(context),
            )
            onDispose {
                MediaController.releaseFuture(future)
                state.controller = null
            }
        }
    }

    DisposableEffect(state.controller) {
        val player = state.controller
        if (player == null) {
            state.currentPlayingId = null
            onDispose {}
        } else {
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    state.currentPlayingId = player.currentMediaItem?.mediaId?.toLongOrNull()
                }
            }
            state.currentPlayingId = player.currentMediaItem?.mediaId?.toLongOrNull()
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
    }

    DisposableEffect(context, isInspection, state.hasAudioPermission) {
        if (isInspection || !state.hasAudioPermission) {
            onDispose {}
        } else {
            var refreshJob: Job? = null
            val observer = MediaStoreAudioObserver(context.contentResolver) {
                refreshJob?.cancel()
                refreshJob = scope.launch {
                    delay(350.milliseconds)
                    state.reloadSongs()
                }
            }
            observer.register()
            onDispose {
                observer.close()
                refreshJob?.cancel()
            }
        }
    }

    LaunchedEffect(state.hasAudioPermission, isInspection) {
        if (state.hasAudioPermission && !isInspection) {
            state.reloadSongs()
            if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) &&
                (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED)
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    return state
}
