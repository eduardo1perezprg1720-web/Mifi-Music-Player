package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.Equalizer
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow

data class EqBand(val index: Int, val freqHz: Int, val levelMb: Int)

data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val minMb: Int = -1500,
    val maxMb: Int = 1500,
    val bands: List<EqBand> = emptyList(),
)

object EqualizerManager {
    val state = MutableStateFlow(EqState())

    private var equalizer: Equalizer? = null
    private var prefs: SharedPreferences? = null

    @OptIn(UnstableApi::class)
    fun attach(context: Context, audioSessionId: Int) {
        release()
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET) return

        val p = context.getSharedPreferences("eq", Context.MODE_PRIVATE)
        prefs = p

        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull() ?: return
        val minMb = eq.bandLevelRange[0].toInt()
        val maxMb = eq.bandLevelRange[1].toInt()
        val enabled = p.getBoolean("enabled", false)

        val bands = (0 until eq.numberOfBands.toInt()).map { i ->
            val level = p.getInt("band_$i", 0).coerceIn(minMb, maxMb)
            eq.setBandLevel(i.toShort(), level.toShort())
            EqBand(i, eq.getCenterFreq(i.toShort()) / 1000, level) // milihercios -> Hz
        }
        eq.enabled = enabled

        equalizer = eq
        state.value = EqState(
            available = true,
            enabled = enabled,
            minMb = minMb,
            maxMb = maxMb,
            bands = bands,
        )
    }

    fun setEnabled(value: Boolean) {
        equalizer?.enabled = value
        prefs?.edit { putBoolean("enabled", value) }
        state.value = state.value.copy(enabled = value)
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val eq = equalizer ?: return
        eq.setBandLevel(index.toShort(), levelMb.toShort())
        prefs?.edit { putInt("band_$index", levelMb) }
        state.value = state.value.copy(
            bands = state.value.bands.map {
                if (it.index == index) it.copy(levelMb = levelMb) else it
            },
        )
    }

    fun reset() {
        for ((index, _, _) in state.value.bands) {
            setBandLevel(index, 0)
        }
    }

    fun release() {
        equalizer?.release()
        equalizer = null
        state.value = EqState()
    }
}
