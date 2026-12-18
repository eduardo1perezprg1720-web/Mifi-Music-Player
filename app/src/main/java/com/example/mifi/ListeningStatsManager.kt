package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

data class TopItemStat(
    val id: String,
    val name: String,
    val subtitle: String,
    val count: Int,
)

data class UserListeningStats(
    val totalPlayTimeMinutes: Long,
    val totalPlaysCount: Int,
    val topSongs: List<TopItemStat>,
    val topArtists: List<TopItemStat>,
    val topAlbums: List<TopItemStat>,
)

object ListeningStatsManager {
    val stats = MutableStateFlow(
        UserListeningStats(
            totalPlayTimeMinutes = 0L,
            totalPlaysCount = 0,
            topSongs = emptyList(),
            topArtists = emptyList(),
            topAlbums = emptyList(),
        ),
    )

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("listening_stats", Context.MODE_PRIVATE)
        loadStats(emptySongsListOrCache())
    }

    fun recordPlayTime(durationMs: Long, song: Song) {
        val p = prefs ?: return
        val addedMinutes = (durationMs / 60_000L).coerceAtLeast(1L)
        val currentTotalMin = p.getLong("total_minutes", 0L) + addedMinutes
        val currentTotalCount = p.getInt("total_plays", 0) + 1

        val songCount = p.getInt("song_${song.id}", 0) + 1
        val artistCount = p.getInt("artist_${song.artist}", 0) + 1
        val albumCount = p.getInt("album_${song.album}", 0) + 1

        p.edit {
            putLong("total_minutes", currentTotalMin)
            putInt("total_plays", currentTotalCount)
            putInt("song_${song.id}", songCount)
            putInt("artist_${song.artist}", artistCount)
            putInt("album_${song.album}", albumCount)
        }

        loadStats()
    }

    private fun emptySongsListOrCache(): List<Song> = emptyList()

    fun loadStats(allSongs: List<Song> = emptyList()) {
        val p = prefs ?: return
        val totalMin = p.getLong("total_minutes", 0L)
        val totalPlays = p.getInt("total_plays", 0)

        val songCountsMap = mutableMapOf<Long, Int>()
        val artistCountsMap = mutableMapOf<String, Int>()
        val albumCountsMap = mutableMapOf<String, Int>()

        p.all.forEach { (key, value) ->
            val count = (value as? Int) ?: 0
            when {
                key.startsWith("song_") -> {
                    key.removePrefix("song_").toLongOrNull()?.let { id ->
                        songCountsMap[id] = count
                    }
                }
                key.startsWith("artist_") -> {
                    val artist = key.removePrefix("artist_")
                    if (artist.isNotBlank()) {
                        artistCountsMap[artist] = count
                    }
                }
                key.startsWith("album_") -> {
                    val album = key.removePrefix("album_")
                    if (album.isNotBlank()) {
                        albumCountsMap[album] = count
                    }
                }
            }
        }

        val topSongs = songCountsMap.entries
            .asSequence()
            .sortedByDescending { (_, value) -> value }
            .take(5)
            .map { (id, count) ->
                val song = allSongs.firstOrNull { (songIdVal, _) -> songIdVal == id }
                TopItemStat(
                    id = id.toString(),
                    name = song?.title ?: "Canción #$id",
                    subtitle = song?.artist ?: "Artista desconocido",
                    count = count,
                )
            }
            .toList()

        val topArtists = artistCountsMap.entries
            .asSequence()
            .sortedByDescending { (_, value) -> value }
            .take(5)
            .map { (artist, count) ->
                TopItemStat(
                    id = artist,
                    name = artist,
                    subtitle = "$count reproducciones",
                    count = count,
                )
            }
            .toList()

        val topAlbums = albumCountsMap.entries
            .asSequence()
            .sortedByDescending { (_, value) -> value }
            .take(5)
            .map { (album, count) ->
                TopItemStat(
                    id = album,
                    name = album,
                    subtitle = "$count reproducciones",
                    count = count,
                )
            }
            .toList()

        stats.value = UserListeningStats(
            totalPlayTimeMinutes = totalMin,
            totalPlaysCount = totalPlays,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
        )
    }
}
