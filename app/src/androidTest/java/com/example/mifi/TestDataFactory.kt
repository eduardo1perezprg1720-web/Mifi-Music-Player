package com.example.mifi

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

object TestDataFactory {

    fun createMockMediaItem(
        id: String = "1",
        title: String = "Test Song Title",
        artist: String = "Test Artist",
        album: String = "Test Album",
    ): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri("content://media/external/audio/media/$id")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setExtras(Bundle().apply { putString("dataPath", "/sdcard/Music/test_song.mp3") })
                    .build(),
            )
            .build()
    }

    fun createMockQueue(count: Int = 3): List<QueueEntry> {
        return (0 until count).map { index ->
            QueueEntry(
                index = index,
                item = createMockMediaItem(
                    id = (index + 1).toString(),
                    title = "Song #${index + 1}",
                    artist = "Artist #${index + 1}",
                    album = "Album #${index + 1}",
                ),
            )
        }
    }
}
