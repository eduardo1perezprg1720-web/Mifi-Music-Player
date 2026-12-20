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
    val albumCount: Int get() = songs.asSequence()
        .map(Song::album)
        .map(String::trim)
        .map(String::lowercase)
        .distinct()
        .count()
    val representativeSongId: Long get() = songs.first().id
}

data class FolderInfo(
    val name: String,
    val path: String,
    val songs: List<Song>,
)

fun List<Song>.toAlbums(): List<AlbumInfo> =
    groupBy { [_, _, _, album] ->
        album.trim().ifEmpty { "Álbum desconocido" }.lowercase()
    }.entries.asSequence().map { [_, songs] ->
        val [_, _, artist, album] = songs.first()
        val albumName = album.trim().ifEmpty { "Álbum desconocido" }
        val artistName = artist.trim().ifEmpty { "Artista desconocido" }
        AlbumInfo(
            name = albumName,
            artist = artistName,
            songs = songs.sortedBy { [_, title] -> title.lowercase() },
        )
    }.sortedBy { [name] -> name.lowercase() }.toList()

fun List<Song>.toArtists(): List<ArtistInfo> =
    groupBy { [_, _, artist] -> artist.trim().ifEmpty { "Artista desconocido" } }
        .entries.asSequence()
        .map { [key, songs] -> ArtistInfo(key, songs) }
        .sortedBy { [name] -> name.lowercase() }
        .toList()

fun List<Song>.toFolders(): List<FolderInfo> =
    groupBy(Song::folderPath)
        .entries.asSequence()
        .map { [folderPath, songs] ->
            val folderName = folderPath.substringAfterLast("/").ifEmpty { "Almacenamiento" }
            FolderInfo(folderName, folderPath, songs)
        }
        .sortedBy { [name] -> name.lowercase() }
        .toList()
