package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

object FavoritesManager {
    val ids = MutableStateFlow<Set<Long>>(emptySet())
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("favorites", Context.MODE_PRIVATE)
        prefs = p
        ids.value = p.getStringSet("ids", emptySet())
            ?.asSequence()
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    fun toggle(id: Long) {
        val updated = if (id in ids.value) ids.value - id else ids.value + id
        ids.value = updated
        prefs?.edit { putStringSet("ids", updated.asSequence().map { it.toString() }.toSet()) }
    }
}
