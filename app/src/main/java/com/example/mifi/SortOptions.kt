package com.example.mifi

enum class SongSortOption(val label: String) {
    TRACK_ASC("Número de pista"),
    TITLE_ASC("Nombre (A-Z)"),
    TITLE_DESC("Nombre (Z-A)"),
    RECENT_FIRST("Más recientes primero"),
    OLDEST_FIRST("Más antiguas primero"),
    DURATION_DESC("Duración: más larga primero"),
    DURATION_ASC("Duración: más corta primero"),
}

fun List<Song>.applySort(option: SongSortOption): List<Song> = when (option) {
    SongSortOption.TRACK_ASC -> sortedBy { (_, _, _, _, _, _, _, _, _, _, trackNumber) ->
        if (trackNumber > 0) trackNumber else Int.MAX_VALUE
    }
    SongSortOption.TITLE_ASC -> sortedBy { (_, title) -> title.lowercase() }
    SongSortOption.TITLE_DESC -> sortedByDescending { (_, title) -> title.lowercase() }
    SongSortOption.RECENT_FIRST -> sortedByDescending { (_, _, _, _, _, _, _, dateAdded) -> dateAdded }
    SongSortOption.OLDEST_FIRST -> sortedBy { (_, _, _, _, _, _, _, dateAdded) -> dateAdded }
    SongSortOption.DURATION_DESC -> sortedByDescending { (_, _, _, _, durationMs) -> durationMs }
    SongSortOption.DURATION_ASC -> sortedBy { (_, _, _, _, durationMs) -> durationMs }
}
