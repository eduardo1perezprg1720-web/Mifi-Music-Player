package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

data class Playlist(val name: String, val songIds: List<Long>)

object PlaylistManager {
    val playlists = MutableStateFlow<List<Playlist>>(emptyList())
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("playlists", Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        val names = p.getStringSet("names", emptySet()).orEmpty().sorted()
        playlists.value = names.map { name ->
            val ids = p.getString("playlist_$name", "").orEmpty()
                .split(",")
                .asSequence()
                .mapNotNull { it.toLongOrNull() }
                .toList()
            Playlist(name, ids)
        }
    }

    fun create(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val p = prefs ?: return
        val names = (p.getStringSet("names", emptySet()).orEmpty() + trimmed).toMutableSet()
        p.edit {
            putStringSet("names", names)
            if (p.getString("playlist_$trimmed", null) == null) {
                putString("playlist_$trimmed", "")
            }
        }
        load()
    }

    fun delete(name: String) {
        val p = prefs ?: return
        val names = (p.getStringSet("names", emptySet()).orEmpty() - name).toMutableSet()
        p.edit {
            putStringSet("names", names)
            remove("playlist_$name")
        }
        load()
    }

    fun rename(oldName: String, newName: String) {
        val trimmed = newName.trim()
        if ((trimmed.isEmpty()) || (trimmed == oldName)) return
        val p = prefs ?: return
        val names = p.getStringSet("names", emptySet()).orEmpty().toMutableSet()
        if (trimmed in names) return
        names.remove(oldName)
        names.add(trimmed)
        val ids = p.getString("playlist_$oldName", "").orEmpty()
        p.edit {
            putStringSet("names", names)
            putString("playlist_$trimmed", ids)
            remove("playlist_$oldName")
        }
        load()
    }

    fun addSong(name: String, songId: Long) {
        val p = prefs ?: return
        val ids = p.getString("playlist_$name", "").orEmpty()
            .split(",")
            .asSequence()
            .mapNotNull { it.toLongOrNull() }
            .toMutableList()
        if (songId !in ids) {
            ids += songId
            p.edit { putString("playlist_$name", ids.joinToString(",")) }
            load()
        }
    }

    fun removeSong(name: String, songId: Long) {
        val p = prefs ?: return
        val ids = p.getString("playlist_$name", "").orEmpty()
            .split(",")
            .asSequence()
            .mapNotNull { it.toLongOrNull() }
            .toMutableList()
        ids.remove(songId)
        p.edit { putString("playlist_$name", ids.joinToString(",")) }
        load()
    }
}
