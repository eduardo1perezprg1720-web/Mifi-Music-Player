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
    val albumCount: Int get() = songs.map { it.album }.distinct().size
}

data class FolderInfo(
    val name: String,
    val path: String,
    val songs: List<Song>
) {
    val representativeSongId: Long get() = songs.first().id
}

fun List<Song>.toAlbums(): List<AlbumInfo> =
    groupBy { it.album to it.artist }
        .map { (key, songs) -> AlbumInfo(key.first, key.second, songs) }
        .sortedBy { it.name.lowercase() }

fun List<Song>.toArtists(): List<ArtistInfo> =
    groupBy { it.artist }
        .map { (artist, songs) -> ArtistInfo(artist, songs) }
        .sortedBy { it.name.lowercase() }

fun List<Song>.toFolders(): List<FolderInfo> =
    groupBy { it.folderPath }
        .map { (path, songs) ->
            val folderName = path.substringAfterLast("/").ifEmpty { "Almacenamiento" }
            FolderInfo(folderName, path, songs)
        }
        .sortedBy { it.name.lowercase() }