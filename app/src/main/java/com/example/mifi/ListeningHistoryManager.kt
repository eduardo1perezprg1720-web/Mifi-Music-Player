package com.example.mifi

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PlayEvent(val songId: Long, val timestamp: Long)

data class WeekSummary(
    val weekNumberInMonth: Int,
    val startDate: String,
    val endDate: String,
    val topSong: Song?,
    val topArtist: String?,
    val songPlays: Int,
    val artistPlays: Int,
)

data class MonthSummary(
    val monthName: String,
    val weeks: List<WeekSummary>,
)

object ListeningHistoryManager {
    val recentSongIds = MutableStateFlow<List<Long>>(emptyList())
    val playEvents = MutableStateFlow<List<PlayEvent>>(emptyList())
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

        val eventsRaw = p.getString("play_events", "").orEmpty()
        val events = eventsRaw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val id = parts[0].toLongOrNull()
                    val ts = parts[1].toLongOrNull()
                    if ((id != null) && (ts != null)) PlayEvent(id, ts) else null
                } else null
            }
        playEvents.value = events

        val countsMap = mutableMapOf<Long, Int>()
        p.all.forEach { (key, value) ->
            if (key.startsWith("count_")) {
                val id = key.removePrefix("count_").toLongOrNull() ?: return@forEach
                val count = (value as? Int) ?: 0
                countsMap[id] = count
            }
        }
        playCounts.value = countsMap
    }

    fun recordPlay(songId: Long) {
        val p = prefs ?: return
        val now = System.currentTimeMillis()

        val currentRecent = recentSongIds.value.asSequence().filter { it != songId }.toMutableList()
        currentRecent.add(0, songId)
        val trimmedRecent = currentRecent.take(100)
        recentSongIds.value = trimmedRecent
        p.edit { putString("recent_ids", trimmedRecent.joinToString(",")) }

        val currentEvents = playEvents.value.toMutableList()
        currentEvents.add(0, PlayEvent(songId, now))
        val trimmedEvents = currentEvents.take(1000)
        playEvents.value = trimmedEvents
        val eventsString = trimmedEvents.joinToString(",") { (songId, timestamp) -> "$songId:$timestamp" }
        p.edit { putString("play_events", eventsString) }

        val currentCount = p.getInt("count_$songId", 0) + 1
        p.edit { putInt("count_$songId", currentCount) }

        val updatedMap = playCounts.value.toMutableMap()
        updatedMap[songId] = currentCount
        playCounts.value = updatedMap
    }

    fun clearHistory() {
        val p = prefs ?: return
        p.edit { clear() }
        recentSongIds.value = emptyList()
        playEvents.value = emptyList()
        playCounts.value = emptyMap()
    }

    fun computeTopForEvents(events: List<PlayEvent>, songs: List<Song>): Pair<Pair<Song?, Int>, Pair<String?, Int>> {
        if (events.isEmpty() || songs.isEmpty()) return Pair(Pair(null, 0), Pair(null, 0))

        val songCountMap = mutableMapOf<Long, Int>()
        val artistCountMap = mutableMapOf<String, Int>()

        for ([songId] in events) {
            songCountMap[songId] = (songCountMap[songId] ?: 0) + 1
            val song = songs.firstOrNull { [id] -> id == songId }
            if ((song != null) && (song.artist.isNotBlank())) {
                artistCountMap[song.artist] = (artistCountMap[song.artist] ?: 0) + 1
            }
        }

        val topSongId = songCountMap.maxByOrNull { entry -> entry.value }?.key
        val topSong = songs.firstOrNull { song -> song.id == topSongId }
        val topSongPlays = topSongId?.let { songCountMap[it] } ?: 0

        val topArtist = artistCountMap.maxByOrNull { entry -> entry.value }?.key
        val topArtistPlays = topArtist?.let { artistCountMap[it] } ?: 0

        return Pair(Pair(topSong, topSongPlays), Pair(topArtist, topArtistPlays))
    }

    fun getCurrentWeekTop(songs: List<Song>): Pair<Pair<Song?, Int>, Pair<String?, Int>> {
        val now = System.currentTimeMillis()
        val weekAgo = now - (7L * 24 * 60 * 60 * 1000)
        val weekEvents = playEvents.value.filter { it.timestamp >= weekAgo }
        return computeTopForEvents(weekEvents, songs)
    }

    fun getMonthlySummaries(songs: List<Song>): List<MonthSummary> {
        val events = playEvents.value
        if (events.isEmpty()) return emptyList()

        val zone = ZoneId.systemDefault()
        val eventsByMonth = events.groupBy { event ->
            val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
            Pair(date.year, date.month)
        }

        val monthNames = mapOf(
            java.time.Month.JANUARY to "Enero",
            java.time.Month.FEBRUARY to "Febrero",
            java.time.Month.MARCH to "Marzo",
            java.time.Month.APRIL to "Abril",
            java.time.Month.MAY to "Mayo",
            java.time.Month.JUNE to "Junio",
            java.time.Month.JULY to "Julio",
            java.time.Month.AUGUST to "Agosto",
            java.time.Month.SEPTEMBER to "Septiembre",
            java.time.Month.OCTOBER to "Octubre",
            java.time.Month.NOVEMBER to "Noviembre",
            java.time.Month.DECEMBER to "Diciembre",
        )

        val summaries = mutableListOf<MonthSummary>()

        for ([yearMonth, monthEvents] in eventsByMonth.entries.sortedByDescending { [key] -> (key.first * 12) + key.second.value }) {
            val [year, month] = yearMonth
            val monthName = "${monthNames[month] ?: month.name} $year"

            val weeks = mutableListOf<WeekSummary>()
            val lengthOfMonth = LocalDate.of(year, month, 1).lengthOfMonth()

            for (w in 1..4) {
                val startDay = ((w - 1) * 7) + 1
                val endDay = if (w == 4) lengthOfMonth else minOf(w * 7, lengthOfMonth)

                val weekEvents = monthEvents.filter { event ->
                    val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
                    date.dayOfMonth in (startDay..endDay)
                }

                val [topSongPair, topArtistPair] = computeTopForEvents(weekEvents, songs)
                weeks.add(
                    WeekSummary(
                        weekNumberInMonth = w,
                        startDate = "$startDay/${month.value}",
                        endDate = "$endDay/${month.value}",
                        topSong = topSongPair.first,
                        topArtist = topArtistPair.first,
                        songPlays = topSongPair.second,
                        artistPlays = topArtistPair.second,
                    ),
                )
            }
            summaries.add(MonthSummary(monthName, weeks))
        }

        return summaries
    }
}
