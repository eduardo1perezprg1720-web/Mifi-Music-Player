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
        compareBy<Song> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
            .thenBy { it.title.lowercase() }
    )
    SongSortOption.TITLE_ASC -> sortedBy { it.title.lowercase() }
    SongSortOption.TITLE_DESC -> sortedByDescending { it.title.lowercase() }
    SongSortOption.RECENT_FIRST -> sortedByDescending { it.dateAdded }
    SongSortOption.OLDEST_FIRST -> sortedBy { it.dateAdded }
    SongSortOption.DURATION_DESC -> sortedByDescending { it.durationMs }
    SongSortOption.DURATION_ASC -> sortedBy { it.durationMs }
}
