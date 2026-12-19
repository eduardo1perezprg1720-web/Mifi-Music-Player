package com.example.mifi

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

object TestDataFactory {

    fun createMockSong(
        id: Long = 1L,
        title: String = "Test Song Title",
        artist: String = "Test Artist",
        album: String = "Test Album",
        durationMs: Long = 210000L,
    ): Song {
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            mimeType = "audio/mpeg",
            uri = Uri.parse("content://media/external/audio/media/$id"),
            dateAdded = 1600000000L,
            folderPath = "/sdcard/Music",
            dataPath = "/sdcard/Music/test_song.mp3",
            trackNumber = 1,
        )
    }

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
