package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

object ListeningHistoryManager {
    val recentSongIds = MutableStateFlow<List<Long>>(emptyList())
    val playCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("history", Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        val recentRaw = p.getString("recent_ids", "").orEmpty()
        recentSongIds.value = recentRaw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }

        val countsMap = mutableMapOf<Long, Int>()
        p.all.forEach { (key, value) ->
            if (key.startsWith("count_")) {
                val id = key.removePrefix("count_").toLongOrNull()
                val count = (value as? Int) ?: 0
                if (id != null) countsMap[id] = count
            }
        }
        playCounts.value = countsMap
    }

    fun recordPlay(songId: Long) {
        val p = prefs ?: return
        val currentRecent = recentSongIds.value.filter { it != songId }.toMutableList()
        currentRecent.add(0, songId)
        val trimmedRecent = currentRecent.take(100)
        recentSongIds.value = trimmedRecent
        p.edit().putString("recent_ids", trimmedRecent.joinToString(",")).apply()

        val currentCount = p.getInt("count_$songId", 0) + 1
        p.edit().putInt("count_$songId", currentCount).apply()

        val updatedMap = playCounts.value.toMutableMap()
        updatedMap[songId] = currentCount
        playCounts.value = updatedMap
    }

    fun clearHistory() {
        val p = prefs ?: return
        p.edit().clear().apply()
        recentSongIds.value = emptyList()
        playCounts.value = emptyMap()
    }
}
