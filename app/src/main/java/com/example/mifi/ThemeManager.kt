package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Igual que el sistema"),
    LIGHT("Claro"),
    DARK("Oscuro"),
    TIDAL("Tidal (Negro Puro & Cian)"),
    DYNAMIC("Dinámico (Material You)"),
    ALBUM_ART("Adaptativo por carátula"),
}

object ThemeManager {
    val mode = MutableStateFlow(ThemeMode.SYSTEM)
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("theme", Context.MODE_PRIVATE)
        prefs = p
        mode.value = ThemeMode.entries.firstOrNull { it.name == p.getString("mode", null) }
            ?: ThemeMode.SYSTEM
    }

    fun setMode(value: ThemeMode) {
        mode.value = value
        prefs?.edit { putString("mode", value.name) }
    }
}
