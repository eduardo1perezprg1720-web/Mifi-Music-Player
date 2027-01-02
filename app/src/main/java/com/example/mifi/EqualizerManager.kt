package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.Equalizer
import android.util.Log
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
        if ((audioSessionId == C.AUDIO_SESSION_ID_UNSET) || (audioSessionId <= 0)) return

        val p = context.getSharedPreferences("eq", Context.MODE_PRIVATE)
        prefs = p

        val eq = runCatching { Equalizer(100, audioSessionId) }
            .getOrElse { runCatching { Equalizer(0, audioSessionId) }.getOrNull() }
            ?: return

        val range = runCatching { eq.bandLevelRange }.getOrNull()
        val numBands = runCatching { eq.numberOfBands }.getOrNull() ?: 0

        if (range == null || numBands <= 0) {
            try {
                eq.release()
            } catch (_: Exception) {
                // El dispositivo puede rechazar la liberacion sin afectar al resto de la app.
            }
            return
        }

        val minMb = range[0].toInt()
        val maxMb = range[1].toInt()
        val enabled = p.getBoolean("enabled", false)

        val bands = (0 until numBands.toInt()).mapNotNull { i ->
            runCatching {
                val level = p.getInt("band_$i", 0).coerceIn(minMb, maxMb)
                try {
                    eq.setBandLevel(i.toShort(), level.toShort())
                } catch (_: Exception) {
                    // Conserva el nivel solicitado si el hardware no admite la banda.
                }
                val centerHz = (runCatching { eq.getCenterFreq(i.toShort()) }.getOrDefault(1000000)) / 1000
                EqBand(i, centerHz, level)
            }.getOrNull()
        }

        if (enabled) {
            runCatching { eq.enabled = true }.onFailure { e ->
                Log.w("EqualizerManager", "Could not enable equalizer on audio session $audioSessionId", e)
            }
        }

        equalizer = eq
        state.value = EqState(
            available = true,
            enabled = enabled && runCatching { eq.enabled }.getOrDefault(true),
            minMb = minMb,
            maxMb = maxMb,
            bands = bands,
        )
    }

    fun setEnabled(value: Boolean) {
        val eq = equalizer
        if (eq != null) {
            val success = runCatching {
                eq.enabled = value
                eq.enabled == value
            }.getOrDefault(false)

            if (!success && value) {
                Log.w("EqualizerManager", "Equalizer enabling rejected by audio hardware HAL")
            }
        }
        prefs?.edit { putBoolean("enabled", value) }
        state.value = state.value.copy(enabled = value)
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val eq = equalizer
        if (eq != null) {
            try {
                eq.setBandLevel(index.toShort(), levelMb.toShort())
            } catch (_: Exception) {
                // Conserva el estado visual si el hardware rechaza el cambio.
            }
        }
        prefs?.edit { putInt("band_$index", levelMb) }
        state.value = state.value.copy(
            bands = state.value.bands.map {
                if (it.index == index) it.copy(levelMb = levelMb) else it
            },
        )
    }

    fun reset() {
        for (band in state.value.bands) {
            setBandLevel(band.index, 0)
        }
    }

    fun release() {
        equalizer?.let { eq ->
            try {
                eq.enabled = false
            } catch (_: Exception) {
                // Ignore hardware cleanup failures.
            }
            try {
                eq.release()
            } catch (_: Exception) {
                // Ignore hardware cleanup failures.
            }
        }
        equalizer = null
        state.value = EqState()
    }
}
