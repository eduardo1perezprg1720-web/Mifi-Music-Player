package com.example.mifi

enum class SongSortOption(val label: String) {
    TRACK_ASC("Número de pista"),
    TITLE_ASC("Nombre (A-Z)"),
    TITLE_DESC("Nombre (Z-A)"),
    RECENT_FIRST("Más recientes primero"),
    OLDEST_FIRST("Más antiguas primero"),
    DURATION_DESC("Duración: más larga primero"),
    DURATION_ASC("Duración: más corta primero")
}

fun List<Song>.applySort(option: SongSortOption): List<Song> = when (option) {
    SongSortOption.TRACK_ASC -> sortedWith(
        compareBy<Song> { [_, _, _, _, _, _, _, _, _, _, trackNumber] ->
            if (trackNumber > 0) trackNumber else Int.MAX_VALUE
        }.thenBy { [_, title] -> title.lowercase() },
    )
    SongSortOption.TITLE_ASC -> sortedBy { [_, title] -> title.lowercase() }
    SongSortOption.TITLE_DESC -> sortedByDescending { [_, title] -> title.lowercase() }
    SongSortOption.RECENT_FIRST -> sortedByDescending(Song::dateAdded)
    SongSortOption.OLDEST_FIRST -> sortedBy(Song::dateAdded)
    SongSortOption.DURATION_DESC -> sortedByDescending(Song::durationMs)
    SongSortOption.DURATION_ASC -> sortedBy(Song::durationMs)
}
