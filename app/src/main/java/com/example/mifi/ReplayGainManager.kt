package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.min
import kotlin.math.pow

@OptIn(UnstableApi::class)
object ReplayGainManager {
    val enabled = MutableStateFlow(true)

    var player: Player? = null
    private var prefs: SharedPreferences? = null
    private var lastGainDb: Double? = null

    fun init(context: Context) {
        val p = context.getSharedPreferences("replaygain", Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
    }

    fun setEnabled(value: Boolean) {
        enabled.value = value
        prefs?.edit()?.putBoolean("enabled", value)?.apply()
        apply()
    }

    fun onTracksChanged(tracks: Tracks) {
        lastGainDb = readGainDb(tracks)
        apply()
    }

    private fun apply() {
        val p = player ?: return
        val gain = lastGainDb
        if (enabled.value && gain != null) {
            // Solo atenuamos: el volumen del reproductor no puede pasar de 1.0
            p.volume = min(1.0, 10.0.pow(gain / 20.0)).toFloat()
            PlaybackInfo.gain.value = "ReplayGain: %+.1f dB".format(gain)
        } else {
            p.volume = 1f
            PlaybackInfo.gain.value = if (gain != null) "ReplayGain: desactivado" else ""
        }
    }

    private fun readGainDb(tracks: Tracks): Double? {
        var trackGain: Double? = null
        var albumGain: Double? = null
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_AUDIO || !group.isSelected) continue
            for (i in 0 until group.length) {
                val metadata = group.getTrackFormat(i).metadata ?: continue
                for (j in 0 until metadata.length()) {
                    val entry = metadata.get(j)
                    if (entry is VorbisComment) {
                        when (entry.key.uppercase()) {
                            "REPLAYGAIN_TRACK_GAIN" -> trackGain = parseDb(entry.value)
                            "REPLAYGAIN_ALBUM_GAIN" -> albumGain = parseDb(entry.value)
                        }
                    }
                }
            }
        }
        return trackGain ?: albumGain
    }

    // "-6.50 dB" -> -6.5
    private fun parseDb(text: String): Double? =
        text.trim().lowercase().removeSuffix("db").trim().replace(',', '.').toDoubleOrNull()
}