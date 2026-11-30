package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

object ArtistImageManager {
    val customImages = MutableStateFlow<Map<String, String>>(emptyMap())
    private var prefs: SharedPreferences? = null
    private var imagesDir: File? = null

    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("artist_images", Context.MODE_PRIVATE)
        imagesDir = File(appContext.filesDir, "artist_avatars").apply { mkdirs() }

        val allEntries = prefs?.all.orEmpty()
        val map = mutableMapOf<String, String>()
        for ((k, v) in allEntries) {
            if (v is String) map[k] = v
        }
        customImages.value = map
    }

    suspend fun setCustomImage(context: Context, artistName: String, uri: Uri) {
        withContext(Dispatchers.IO) {
            val dir = imagesDir ?: return@withContext
            val fileName = "artist_${artistName.hashCode()}.png"
            val file = File(dir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val path = file.absolutePath
            prefs?.edit()?.putString(artistName, path)?.apply()
            customImages.value = customImages.value + (artistName to path)
        }
    }

    fun removeCustomImage(artistName: String) {
        val path = prefs?.getString(artistName, null)
        if (path != null) {
            runCatching { File(path).delete() }
        }
        prefs?.edit()?.remove(artistName)?.apply()
        customImages.value = customImages.value - artistName
    }
}
