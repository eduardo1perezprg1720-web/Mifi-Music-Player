package com.example.mifi

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import androidx.annotation.OptIn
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

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var audioManager: AudioManager

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = updateOutputDeviceLabel()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = updateOutputDeviceLabel()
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
                if (::player.isInitialized && player.isPlaying) {
                    val duration = player.duration
                    val position = player.currentPosition
                    val songId = currentPlayingSongId
                    if (songId != null && !hasRecordedCurrentSong && duration > 0) {
                        if (position >= duration * 0.8) {
                            hasRecordedCurrentSong = true
                            ListeningHistoryManager.recordPlay(songId)
                            val allSongs = MusicRepository(applicationContext).loadSongs()
                            val currentSong = allSongs.firstOrNull { it.id == songId }
                            if (currentSong != null) {
                                ListeningStatsManager.recordPlayTime(duration, currentSong)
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
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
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
    if (hz % 1000 == 0) (hz / 1000).toString() else "%.1f".format(hz / 1000.0)

private typealias HzString = String
