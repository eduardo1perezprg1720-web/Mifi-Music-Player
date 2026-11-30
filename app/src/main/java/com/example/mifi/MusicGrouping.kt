package com.example.mifi

data class AlbumInfo(
    val name: String,
    val artist: String,
    val songs: List<Song>
) {
    val representativeSongId: Long get() = songs.first().id
}

data class ArtistInfo(
    val name: String,
    val songs: List<Song>
) {
    val albumCount: Int get() = songs.map { it.album.trim().lowercase() }.distinct().size
    val representativeSongId: Long get() = songs.first().id
}

data class FolderInfo(
    val name: String,
    val path: String,
    val songs: List<Song>
) {
    val representativeSongId: Long get() = songs.first().id
}

fun List<Song>.toAlbums(): List<AlbumInfo> =
    groupBy { song ->
        song.album.trim().ifEmpty { "Álbum desconocido" }.lowercase()
    }.map { (_, songs) ->
        val representative = songs.first()
        val albumName = representative.album.trim().ifEmpty { "Álbum desconocido" }
        val artistName = representative.artist.trim().ifEmpty { "Artista desconocido" }
        AlbumInfo(
            name = albumName,
            artist = artistName,
            songs = songs.sortedBy { it.title.lowercase() }
        )
    }.sortedBy { it.name.lowercase() }

fun List<Song>.toArtists(): List<ArtistInfo> =
    groupBy { it.artist.trim().ifEmpty { "Artista desconocido" } }
        .map { (artist, songs) -> ArtistInfo(artist, songs) }
        .sortedBy { it.name.lowercase() }

fun List<Song>.toFolders(): List<FolderInfo> =
    groupBy { it.folderPath }
        .map { (path, songs) ->
            val folderName = path.substringAfterLast("/").ifEmpty { "Almacenamiento" }
            FolderInfo(folderName, path, songs)
        }
        .sortedBy { it.name.lowercase() }
