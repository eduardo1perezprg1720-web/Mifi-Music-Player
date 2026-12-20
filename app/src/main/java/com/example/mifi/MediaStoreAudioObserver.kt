package com.example.mifi

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore

internal class MediaStoreAudioObserver(
    private val contentResolver: ContentResolver,
    private val onChanged: () -> Unit,
) : AutoCloseable {
    private var isRegistered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            onChanged()
        }
    }

    fun register() {
        if (isRegistered) return
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )
        isRegistered = true
    }

    override fun close() {
        if (!isRegistered) return
        contentResolver.unregisterContentObserver(observer)
        isRegistered = false
    }
}
