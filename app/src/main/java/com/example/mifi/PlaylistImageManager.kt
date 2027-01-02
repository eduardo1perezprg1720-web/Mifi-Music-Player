package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

object PlaylistImageManager {
    val customImages = MutableStateFlow<Map<String, String>>(emptyMap())
    private var prefs: SharedPreferences? = null
    private var imagesDir: File? = null

    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("playlist_images", Context.MODE_PRIVATE)
        imagesDir = File(appContext.filesDir, "playlist_covers").apply { mkdirs() }

        val map = mutableMapOf<String, String>()
        for ((key, value) in prefs?.all.orEmpty()) {
            val path = (value as? String) ?: continue
            map[key] = path
        }
        customImages.value = map
    }

    suspend fun setCustomImage(context: Context, playlistName: String, uri: Uri) {
        withContext(Dispatchers.IO) {
            val dir = imagesDir ?: return@withContext
            val fileName = "playlist_${playlistName.hashCode()}.png"
            val file = File(dir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val path = file.absolutePath
            prefs?.edit { putString(playlistName, path) }
            customImages.value += (playlistName to path)
        }
    }

    fun removeCustomImage(playlistName: String) {
        val path = prefs?.getString(playlistName, null)
        if (path != null) {
            try {
                File(path).delete()
            } catch (_: Exception) {
                // Ignore file cleanup failures.
            }
        }
        prefs?.edit { remove(playlistName) }
        customImages.value -= playlistName
    }
}
