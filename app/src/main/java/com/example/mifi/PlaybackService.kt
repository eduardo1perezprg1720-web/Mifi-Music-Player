package com.example.mifi

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import kotlin.time.Duration.Companion.seconds
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var trackingJob: Job? = null
    private var currentPlayingSongId: Long? = null
    private var hasRecordedCurrentSong = false
    private var isRestoringPlayback = false
    private var mayClearSavedPlayback = false

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var audioManager: AudioManager
    private val playbackPreferences by lazy {
        getSharedPreferences(PLAYBACK_PREFERENCES, MODE_PRIVATE)
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            updateOutputDeviceLabel()
            if (::player.isInitialized) {
                EqualizerManager.attach(applicationContext, player.audioSessionId)
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            updateOutputDeviceLabel()
            if (::player.isInitialized) {
                EqualizerManager.attach(applicationContext, player.audioSessionId)
            }
        }
    }

    private val librarySessionCallback = object : MediaLibrarySession.Callback {
        @Suppress("DEPRECATION")
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
                .add(Player.COMMAND_PLAY_PAUSE)
                .add(Player.COMMAND_STOP)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .build()
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            }
            if ((keyEvent != null) && (keyEvent.action == KeyEvent.ACTION_DOWN)) {
                when (keyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_NEXT,
                    KeyEvent.KEYCODE_MEDIA_STEP_FORWARD,
                    KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> {
                        if (player.hasNextMediaItem()) {
                            player.seekToNextMediaItem()
                        } else {
                            player.seekToNext()
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                    KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD,
                    KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> {
                        if (player.hasPreviousMediaItem()) {
                            player.seekToPreviousMediaItem()
                        } else {
                            player.seekToPrevious()
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_MEDIA_PLAY,
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        if (player.isPlaying) player.pause() else player.play()
                        return true
                    }
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId("mifi_root")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("MiFi Biblioteca")
                        .setIsPlayable(false)
                        .setIsBrowsable(true)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            parent: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.of(), params)
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        ReplayGainManager.init(applicationContext)

        audioManager = getSystemService(AudioManager::class.java)
        updateOutputDeviceLabel()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                PlaybackInfo.source.value =
                    "${codecName(format.sampleMimeType)} · ${khz(format.sampleRate)} kHz · " +
                            "${format.channelCount} canales (${format.bitrate.let { if (it > 0) "${it / 1000} kbps" else "Lossless/Hi-Res" }})"
            }

            override fun onAudioTrackInitialized(
                eventTime: AnalyticsListener.EventTime,
                audioTrackConfig: AudioSink.AudioTrackConfig
            ) {
                PlaybackInfo.output.value =
                    "${encodingName(audioTrackConfig.encoding)} · " +
                            "${khz(audioTrackConfig.sampleRate)} kHz"
                PlaybackInfo.bitPerfect.value = audioTrackConfig.encoding >= C.ENCODING_PCM_24BIT
            }
        })

        ListeningHistoryManager.init(applicationContext)
        ListeningStatsManager.init(applicationContext)

        trackingJob = serviceScope.launch {
            while (true) {
                delay(1.seconds)
                if ((::player.isInitialized) && (player.mediaItemCount > 0)) {
                    persistPlaybackState()
                }
                if (::player.isInitialized && player.isPlaying) {
                    val duration = player.duration
                    val position = player.currentPosition
                    val songId = currentPlayingSongId
                    if ((songId != null) && (!hasRecordedCurrentSong) && (duration > 0)) {
                        if (position >= (duration * 0.8)) {
                            hasRecordedCurrentSong = true
                            ListeningHistoryManager.recordPlay(songId)
                            val allSongs = MusicRepository(applicationContext).loadSongs()
                            val currentSong = allSongs.firstOrNull { (id) -> id == songId }
                            currentSong?.let {
                                ListeningStatsManager.recordPlayTime(duration, it)
                            }
                        }
                    }
                }
            }
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqualizerManager.attach(applicationContext, audioSessionId)
            }

            override fun onTracksChanged(tracks: Tracks) {
                ReplayGainManager.onTracksChanged(tracks)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentPlayingSongId = mediaItem?.mediaId?.toLongOrNull()
                hasRecordedCurrentSong = false
            }

            override fun onEvents(player: Player, events: Player.Events) {
                persistPlaybackState()
            }
        })

        ReplayGainManager.player = player
        EqualizerManager.attach(applicationContext, player.audioSessionId)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, librarySessionCallback)
            .setSessionActivity(sessionActivityIntent)
            .build()

        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        restoreSavedPlayback()
    }

    private fun updateOutputDeviceLabel() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val activeDevice = devices.firstOrNull {
            (it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) ||
                ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) && (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)) ||
                (it.type == AudioDeviceInfo.TYPE_USB_DEVICE) ||
                (it.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                (it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET) ||
                (it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        }
        PlaybackInfo.outputDevice.value = activeDevice?.productName?.toString() ?: "Dispositivo de audio activo"
        PlaybackInfo.deviceSampleRates.value = activeDevice?.sampleRates
            ?.asSequence()
            ?.sorted()
            ?.joinToString(", ") { (it / 1000.0).toString().trimEnd('0').trimEnd('.') }
            ?.let { if (it.isEmpty()) "no reportadas" else "$it kHz" }
            ?: ""
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaLibrarySession? = mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistPlaybackState()
        if ((!player.playWhenReady) || (player.mediaItemCount == 0)) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistPlaybackState()
        serviceJob.cancel()
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        EqualizerManager.release()
        ReplayGainManager.player = null
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    private fun persistPlaybackState() {
        if (!::player.isInitialized || isRestoringPlayback) return

        if (player.mediaItemCount == 0) {
            if (mayClearSavedPlayback) clearSavedPlayback()
            return
        }

        val queueIds = mutableListOf<Long>()
        for (index in 0 until player.mediaItemCount) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: return
            if (id <= 0L) return
            queueIds.add(id)
        }
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in queueIds.indices) return

        playbackPreferences.edit {
            putString(KEY_QUEUE_IDS, queueIds.joinToString(","))
            putInt(KEY_CURRENT_INDEX, currentIndex)
            putLong(KEY_POSITION_MS, player.currentPosition.coerceAtLeast(0L))
            putBoolean(KEY_SHUFFLE_ENABLED, player.shuffleModeEnabled)
            putInt(KEY_REPEAT_MODE, player.repeatMode)
        }
        mayClearSavedPlayback = true
    }

    private fun restoreSavedPlayback() {
        val queueIdsValue = playbackPreferences.getString(KEY_QUEUE_IDS, null)
        if (queueIdsValue == null) {
            mayClearSavedPlayback = true
            return
        }

        val queueIds = parsePlaybackQueueIds(queueIdsValue)
        if (queueIds == null) {
            clearSavedPlayback()
            mayClearSavedPlayback = true
            return
        }

        val savedCurrentIndex =
            playbackPreferences.getInt(KEY_CURRENT_INDEX, 0).coerceIn(queueIds.indices)
        val savedPositionMs = playbackPreferences.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L)
        val shuffleEnabled = playbackPreferences.getBoolean(KEY_SHUFFLE_ENABLED, false)
        val repeatMode = when (playbackPreferences.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)) {
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }

        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, audioPermission) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Playback restore skipped because audio permission is not granted.")
            return
        }

        isRestoringPlayback = true
        serviceScope.launch {
            var restoreAttemptCompleted = false
            try {
                val songsById = MusicRepository(applicationContext)
                    .loadSongs()
                    .associateBy(Song::id)

                if (player.mediaItemCount == 0) {
                    val restoredQueue = resolvePlaybackQueue(
                        savedMediaIds = queueIds,
                        savedCurrentIndex = savedCurrentIndex,
                        savedPositionMs = savedPositionMs,
                        availableMediaIds = songsById.keys,
                    )

                    if (restoredQueue == null) {
                        clearSavedPlayback()
                    } else {
                        val [_, _, _, _, durationMs] =
                            songsById.getValue(restoredQueue.mediaIds[restoredQueue.currentIndex])
                        val positionMs = restoredQueue.positionMs
                            .coerceAtMost(durationMs.coerceAtLeast(0L))

                        player.setMediaItems(
                            restoredQueue.mediaIds.map { songsById.getValue(it).toMediaItem() },
                            restoredQueue.currentIndex,
                            positionMs,
                        )
                        player.shuffleModeEnabled = shuffleEnabled
                        player.repeatMode = repeatMode
                        player.prepare()
                        player.pause()
                    }
                }
                restoreAttemptCompleted = true
            } catch (error: SecurityException) {
                Log.w(TAG, "Playback restore could not access the audio library.", error)
            } finally {
                isRestoringPlayback = false
                if (restoreAttemptCompleted) {
                    mayClearSavedPlayback = true
                    persistPlaybackState()
                }
            }
        }
    }

    private fun clearSavedPlayback() {
        playbackPreferences.edit {
            remove(KEY_QUEUE_IDS)
            remove(KEY_CURRENT_INDEX)
            remove(KEY_POSITION_MS)
            remove(KEY_SHUFFLE_ENABLED)
            remove(KEY_REPEAT_MODE)
        }
    }

    private companion object {
        const val TAG = "PlaybackService"
        const val PLAYBACK_PREFERENCES = "playback_state"
        const val KEY_QUEUE_IDS = "queue_ids"
        const val KEY_CURRENT_INDEX = "current_index"
        const val KEY_POSITION_MS = "position_ms"
        const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
        const val KEY_REPEAT_MODE = "repeat_mode"
    }
}

private fun codecName(mime: String?): String = when (mime) {
    "audio/flac" -> "FLAC Hi-Res"
    "audio/alac" -> "ALAC Lossless"
    "audio/mpeg" -> "MP3"
    "audio/mp4a-latm" -> "AAC High Quality"
    "audio/raw" -> "WAV/PCM Master"
    "audio/vorbis" -> "Vorbis"
    "audio/opus" -> "Opus"
    else -> mime?.substringAfter("/") ?: "?"
}

@OptIn(UnstableApi::class)
private fun encodingName(encoding: Int): String = when (encoding) {
    C.ENCODING_PCM_16BIT -> "PCM 16 bits (CD Quality)"
    C.ENCODING_PCM_24BIT -> "PCM 24 bits (Hi-Res Lossless)"
    C.ENCODING_PCM_32BIT -> "PCM 32 bits (Master Lossless)"
    C.ENCODING_PCM_FLOAT -> "PCM float 32 bits (Studio Master)"
    else -> "codificación $encoding"
}

private fun khz(hz: Int): HzString =
    if ((hz % 1000) == 0) (hz / 1000).toString() else "%.1f".format(hz / 1000.0)

private typealias HzString = String
