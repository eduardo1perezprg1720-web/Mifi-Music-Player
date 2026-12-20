package com.example.mifi

data class AlbumInfo(
    val name: String,
    val artist: String,
    val songs: List<Song>,
) {
    val representativeSongId: Long get() = songs.first().id
}

data class ArtistInfo(
    val name: String,
    val songs: List<Song>,
) {
    val albumCount: Int get() = songs.asSequence().map { it.album.trim().lowercase() }.distinct().count()
    val representativeSongId: Long get() = songs.first().id
}

data class FolderInfo(
    val name: String,
    val path: String,
    val songs: List<Song>,
)

fun List<Song>.toAlbums(): List<AlbumInfo> =
    groupBy { song ->
        song.album.trim().ifEmpty { "Álbum desconocido" }.lowercase()
    }.entries.asSequence().map { entry ->
        val songs = entry.value
        val representative = songs.first()
        val albumName = representative.album.trim().ifEmpty { "Álbum desconocido" }
        val artistName = representative.artist.trim().ifEmpty { "Artista desconocido" }
        AlbumInfo(
            name = albumName,
            artist = artistName,
            songs = songs.sortedBy { it.title.lowercase() },
        )
    }.sortedBy { it.name.lowercase() }.toList()

fun List<Song>.toArtists(): List<ArtistInfo> =
    groupBy { it.artist.trim().ifEmpty { "Artista desconocido" } }
        .entries.asSequence()
        .map { entry -> ArtistInfo(entry.key, entry.value) }
        .sortedBy { it.name.lowercase() }
        .toList()

fun List<Song>.toFolders(): List<FolderInfo> =
    groupBy { it.folderPath }
        .entries.asSequence()
        .map { entry ->
            val folderPath = entry.key
            val folderName = folderPath.substringAfterLast("/").ifEmpty { "Almacenamiento" }
            FolderInfo(folderName, folderPath, entry.value)
        }
        .sortedBy { it.name.lowercase() }
        .toList()
