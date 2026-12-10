package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

object CrossfadeManager {
    val durationSec = MutableStateFlow(0)
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences("crossfade", Context.MODE_PRIVATE)
        prefs = p
        durationSec.value = p.getInt("duration_sec", 0)
    }

    fun setDuration(sec: Int) {
        val clamped = sec.coerceIn(0, 12)
        durationSec.value = clamped
        prefs?.edit { putInt("duration_sec", clamped) }
    }
}
