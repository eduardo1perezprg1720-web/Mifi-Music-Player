package com.example.mifi

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var audioManager: AudioManager

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = updateOutputDeviceLabel()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = updateOutputDeviceLabel()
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

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqualizerManager.attach(applicationContext, audioSessionId)
            }

            override fun onTracksChanged(tracks: Tracks) {
                ReplayGainManager.onTracksChanged(tracks)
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

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()

        audioManager.registerAudioDeviceCallback(deviceCallback, null)
    }

    private fun updateOutputDeviceLabel() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val activeDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }
        PlaybackInfo.outputDevice.value = activeDevice?.productName?.toString() ?: "Dispositivo de audio activo"
        PlaybackInfo.deviceSampleRates.value = activeDevice?.sampleRates
            ?.sorted()
            ?.joinToString(", ") { "${it / 1000.0}".trimEnd('0').trimEnd('.') }
            ?.let { if (it.isEmpty()) "no reportadas" else "$it kHz" }
            ?: ""
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        EqualizerManager.release()
        ReplayGainManager.player = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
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

private fun encodingName(encoding: Int): String = when (encoding) {
    C.ENCODING_PCM_16BIT -> "PCM 16 bits (CD Quality)"
    C.ENCODING_PCM_24BIT -> "PCM 24 bits (Hi-Res Lossless)"
    C.ENCODING_PCM_32BIT -> "PCM 32 bits (Master Lossless)"
    C.ENCODING_PCM_FLOAT -> "PCM float 32 bits (Studio Master)"
    else -> "codificación $encoding"
}

private fun khz(hz: Int): HzString =
    if (hz % 1000 == 0) "${hz / 1000}" else "%.1f".format(hz / 1000.0)

private typealias HzString = String