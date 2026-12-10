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
    val albumCount: Int get() = songs.asSequence().map { (_, _, album) -> album.trim().lowercase() }.distinct().count()
    val representativeSongId: Long get() = songs.first().id
}

data class FolderInfo(
    val name: String,
    val path: String,
    val songs: List<Song>,
)

fun List<Song>.toAlbums(): List<AlbumInfo> =
    groupBy { (_, _, _, album) ->
        album.trim().ifEmpty { "Álbum desconocido" }.lowercase()
    }.entries.asSequence().map { (_, songs) ->
        val representative = songs.first()
        val albumName = representative.album.trim().ifEmpty { "Álbum desconocido" }
        val artistName = representative.artist.trim().ifEmpty { "Artista desconocido" }
        AlbumInfo(
            name = albumName,
            artist = artistName,
            songs = songs.sortedBy { (_, title) -> title.lowercase() },
        )
    }.sortedBy { it.name.lowercase() }.toList()

fun List<Song>.toArtists(): List<ArtistInfo> =
    groupBy { (_, _, artist) -> artist.trim().ifEmpty { "Artista desconocido" } }
        .entries.asSequence()
        .map { (artist, songs) -> ArtistInfo(artist, songs) }
        .sortedBy { it.name.lowercase() }
        .toList()

fun List<Song>.toFolders(): List<FolderInfo> =
    groupBy { (_, _, _, _, _, _, _, _, folderPath) -> folderPath }
        .entries.asSequence()
        .map { (path, songs) ->
            val folderName = path.substringAfterLast("/").ifEmpty { "Almacenamiento" }
            FolderInfo(folderName, path, songs)
        }
        .sortedBy { it.name.lowercase() }
        .toList()
