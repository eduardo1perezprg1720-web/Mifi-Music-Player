package com.example.mifi

import android.content.ContentUris
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.example.mifi.ui.theme.MiFiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

enum class LibraryTab { CANCIONES, ALBUMES, ARTISTAS, CARPETAS, FAVORITOS, PLAYLIST, HISTORIAL }

private sealed class LibraryDestination {
    object Tabs : LibraryDestination()
    data class AlbumDetail(val album: AlbumInfo) : LibraryDestination()
    data class ArtistDetail(val artist: ArtistInfo) : LibraryDestination()
    data class FolderDetail(val folder: FolderInfo) : LibraryDestination()
    data class PlaylistDetail(val playlist: Playlist) : LibraryDestination()
    object ListeningStats : LibraryDestination()
}

private fun List<Song>.matching(q: String): List<Song> =
    if (q.isEmpty()) this else filter { (_, title, artist, album) ->
        title.contains(q, ignoreCase = true) ||
            artist.contains(q, ignoreCase = true) ||
            album.contains(q, ignoreCase = true)
    }

@Composable
fun LibraryContent(
    modifier: Modifier = Modifier,
    songs: List<Song>,
    selectedTab: LibraryTab,
    currentPlayingId: Long?,
    query: String,
    sortOption: SongSortOption,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onPickArtistImage: (String) -> Unit,
    onPickPlaylistCover: (String) -> Unit,
    onDetailActiveChanged: (Boolean) -> Unit = {},
) {
    var destination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.Tabs) }
    val favorites by FavoritesManager.ids.collectAsState()

    LaunchedEffect(selectedTab) {
        destination = LibraryDestination.Tabs
    }

    LaunchedEffect(destination) {
        onDetailActiveChanged(destination != LibraryDestination.Tabs)
    }

    BackHandler(enabled = destination != LibraryDestination.Tabs) {
        destination = LibraryDestination.Tabs
    }

    val albums = remember(songs) { songs.toAlbums() }
    val artists = remember(songs) { songs.toArtists() }
    val folders = remember(songs) { songs.toFolders() }

    when (val dest = destination) {
        is LibraryDestination.AlbumDetail -> {
            DetailScreen(
                modifier = modifier,
                title = dest.album.name,
                subtitle = dest.album.artist,
                representativeSongId = dest.album.representativeSongId,
                artistNameForAvatar = null,
                songs = dest.album.songs,
                favorites = favorites,
                currentPlayingId = currentPlayingId,
                onBack = { destination = LibraryDestination.Tabs },
                onPlaySongs = onPlaySongs,
                onAddNext = onAddNext,
                onAddToEnd = onAddToEnd,
                onDelete = onDelete,
            )
            return
        }
        is LibraryDestination.ArtistDetail -> {
            DetailScreen(
                modifier = modifier,
                title = dest.artist.name,
                subtitle = "${dest.artist.songs.size} canciones",
                representativeSongId = dest.artist.representativeSongId,
                artistNameForAvatar = dest.artist.name,
                songs = dest.artist.songs,
                favorites = favorites,
                currentPlayingId = currentPlayingId,
                onBack = { destination = LibraryDestination.Tabs },
                onPlaySongs = onPlaySongs,
                onAddNext = onAddNext,
                onAddToEnd = onAddToEnd,
                onDelete = onDelete
            )
            return
        }
        is LibraryDestination.FolderDetail -> {
            DetailScreen(
                modifier = modifier,
                title = dest.folder.name,
                subtitle = "",
                representativeSongId = dest.folder.songs.firstOrNull()?.id,
                artistNameForAvatar = null,
                songs = dest.folder.songs,
                favorites = favorites,
                currentPlayingId = currentPlayingId,
                onBack = { destination = LibraryDestination.Tabs },
                onPlaySongs = onPlaySongs,
                onAddNext = onAddNext,
                onAddToEnd = onAddToEnd,
                onDelete = onDelete
            )
            return
        }
        is LibraryDestination.PlaylistDetail -> {
            val playlistSongs = remember(dest.playlist, songs) {
                dest.playlist.songIds.mapNotNull { id -> songs.firstOrNull { (songId) -> songId == id } }
            }
            val firstSongId = playlistSongs.firstOrNull()?.id
            val customImages by PlaylistImageManager.customImages.collectAsState()
            val hasCustomCover = customImages.containsKey(dest.playlist.name)

            DetailScreen(
                modifier = modifier,
                title = dest.playlist.name,
                subtitle = "Lista de reproducción",
                representativeSongId = firstSongId,
                playlistNameForCover = dest.playlist.name,
                songs = playlistSongs,
                favorites = favorites,
                currentPlayingId = currentPlayingId,
                onBack = { destination = LibraryDestination.Tabs },
                onPlaySongs = onPlaySongs,
                onAddNext = onAddNext,
                onAddToEnd = onAddToEnd,
                onDelete = { song -> PlaylistManager.removeSong(dest.playlist.name, song.id) },
                onPickPlaylistCover = onPickPlaylistCover,
                onRemovePlaylistCover = { name -> PlaylistImageManager.removeCustomImage(name) },
                hasCustomCover = hasCustomCover
            )
            return
        }
        is LibraryDestination.ListeningStats -> {
            ListeningStatsScreen(
                songs = songs,
                onBack = { destination = LibraryDestination.Tabs }
            )
            return
        }
        LibraryDestination.Tabs -> Unit
    }

    Box(modifier = modifier.fillMaxSize()) {
        val q = query.trim()

        when (selectedTab) {
            LibraryTab.CANCIONES -> {
                val filtered = remember(songs, q, sortOption) {
                    songs.matching(q).applySort(sortOption)
                }
                SongList(
                    filtered,
                    favorites,
                    currentPlayingId = currentPlayingId,
                    onClick = { index -> onPlaySongs(filtered, index) },
                    onAddNext = onAddNext,
                    onAddToEnd = onAddToEnd,
                    onDelete = onDelete
                )
            }
            LibraryTab.ALBUMES -> {
                val filtered = remember(albums, q) {
                    if (q.isEmpty()) albums else albums.filter {
                        it.name.contains(q, ignoreCase = true) ||
                                it.artist.contains(q, ignoreCase = true)
                    }
                }
                AlbumGrid(filtered) { album -> destination = LibraryDestination.AlbumDetail(album) }
            }
            LibraryTab.ARTISTAS -> {
                val filtered = remember(artists, q) {
                    if (q.isEmpty()) artists else artists.filter {
                        it.name.contains(q, ignoreCase = true)
                    }
                }
                ArtistList(
                    artists = filtered,
                    onClick = { artist -> destination = LibraryDestination.ArtistDetail(artist) },
                    onPickImage = onPickArtistImage
                )
            }
            LibraryTab.CARPETAS -> {
                val filtered = remember(folders, q) {
                    if (q.isEmpty()) folders else folders.filter {
                        it.name.contains(q, ignoreCase = true) ||
                                it.path.contains(q, ignoreCase = true)
                    }
                }
                FolderList(filtered) { folder -> destination = LibraryDestination.FolderDetail(folder) }
            }
            LibraryTab.FAVORITOS -> {
                val favoriteSongs = remember(songs, favorites) { songs.filter { it.id in favorites } }
                val filtered = remember(favoriteSongs, q, sortOption) {
                    favoriteSongs.matching(q).applySort(sortOption)
                }
                if (favoriteSongs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Aún no tienes favoritos.\nToca los tres puntos de una canción o el corazón en la pantalla de reproducción.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    SongList(
                        filtered,
                        favorites,
                        currentPlayingId = currentPlayingId,
                        onClick = { index -> onPlaySongs(filtered, index) },
                        onAddNext = onAddNext,
                        onAddToEnd = onAddToEnd,
                        onDelete = onDelete
                    )
                }
            }
            LibraryTab.PLAYLIST -> {
                PlaylistSection(
                    onOpenPlaylist = { playlist -> destination = LibraryDestination.PlaylistDetail(playlist) },
                    onPickPlaylistCover = onPickPlaylistCover
                )
            }
            LibraryTab.HISTORIAL -> {
                HistorySection(
                    songs = songs,
                    favorites = favorites,
                    currentPlayingId = currentPlayingId,
                    onPlaySongs = onPlaySongs,
                    onAddNext = onAddNext,
                    onAddToEnd = onAddToEnd,
                    onDelete = onDelete,
                    onOpenStats = { destination = LibraryDestination.ListeningStats }
                )
            }
        }
    }
}

@Composable
fun AlphabetIndexBar(
    songs: List<Song>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier
) {
    val alphabet = remember { ('A'..'Z') + '#' }
    val scope = rememberCoroutineScope()
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .width(36.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .pointerInput(songs) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        touchY = offset.y
                        val totalHeight = size.height.toFloat().coerceAtLeast(1f)
                        val index = ((offset.y / totalHeight) * alphabet.size).toInt().coerceIn(0, alphabet.size - 1)
                        val letter = alphabet[index]
                        activeLetter = letter
                        val targetIndex = songs.indexOfFirst {
                            val firstChar = it.title.trim().uppercase().firstOrNull() ?: '#'
                            if (letter == '#') !firstChar.isLetter() else firstChar == letter
                        }
                        if (targetIndex != -1) {
                            scope.launch { listState.scrollToItem(targetIndex) }
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        touchY = change.position.y
                        val totalHeight = size.height.toFloat().coerceAtLeast(1f)
                        val index = ((change.position.y / totalHeight) * alphabet.size).toInt().coerceIn(0, alphabet.size - 1)
                        val letter = alphabet[index]
                        activeLetter = letter
                        val targetIndex = songs.indexOfFirst {
                            val firstChar = it.title.trim().uppercase().firstOrNull() ?: '#'
                            if (letter == '#') !firstChar.isLetter() else firstChar == letter
                        }
                        if (targetIndex != -1) {
                            scope.launch { listState.scrollToItem(targetIndex) }
                        }
                    },
                    onDragEnd = { activeLetter = null },
                    onDragCancel = { activeLetter = null }
                )
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        val containerHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Column(
            modifier = Modifier.fillMaxHeight().padding(end = 4.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            alphabet.forEach { char ->
                Text(
                    text = char.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeLetter == char) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontWeight = if (activeLetter == char) FontWeight.Bold else FontWeight.Normal
                )
            }
        }

        activeLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .offset(x = (-46).dp, y = (touchY - (containerHeight / 2f)).dp)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun SongList(
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onClick: (Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val bottomBarPad = LocalBottomBarContentPadding.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = if (songs.size > 8) 28.dp else 0.dp),
            contentPadding = PaddingValues(
                start = 4.dp,
                top = 4.dp,
                end = 4.dp,
                bottom = 4.dp + bottomBarPad
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isFavorite = song.id in favorites,
                    isCurrent = song.id == currentPlayingId,
                    onClick = { onClick(index) },
                    onToggleFavorite = { FavoritesManager.toggle(song.id) },
                    onPlayNext = { onAddNext(song) },
                    onAddToEnd = { onAddToEnd(song) },
                ) { onDelete(song) }
            }
        }

        if (songs.size > 8) {
            AlphabetIndexBar(
                songs = songs,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = bottomBarPad)
            )
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    isFavorite: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToEnd: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(value = false) }
    var showAddToPlaylist by remember { mutableStateOf(value = false) }
    var showTagEditor by remember { mutableStateOf(value = false) }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(songId = song.id) { showAddToPlaylist = false }
    }

    if (showTagEditor) {
        TagEditorDialog(
            song = song,
            onDismiss = { showTagEditor = false },
            onSongUpdated = { onDelete() }
        )
    }

    ListItem(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            AlbumArtThumbnail(songId = song.id, size = 48.dp, pixels = 128)
        },
        headlineContent = {
            Text(
                song.title,
                maxLines = 1,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Unspecified,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
            )
        },
        supportingContent = { Text(song.artist, maxLines = 1) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isFavorite) {
                    Icon(
                        PlayerIcons.Favorite,
                        contentDescription = "Favorita",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(PlayerIcons.MoreVert, contentDescription = "Opciones")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = liquidGlassMenuContainerColor(),
                        shape = RoundedCornerShape(16.dp),
                        border = liquidGlassBorder()
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos") },
                            onClick = { onToggleFavorite(); menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir a lista de reproducción") },
                            onClick = { showAddToPlaylist = true; menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar información") },
                            onClick = { showTagEditor = true; menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Reproducir a continuación") },
                            onClick = { onPlayNext(); menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir al final de la cola") },
                            onClick = { onAddToEnd(); menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Eliminar de mi teléfono",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { onDelete(); menuExpanded = false }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(songId: Long, onDismiss: () -> Unit) {
    val playlists by PlaylistManager.playlists.collectAsState()
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { name: String ->
                PlaylistManager.create(name)
                PlaylistManager.addSong(name, songId)
                showCreate = false
                onDismiss()
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        title = { Text("Añadir a lista de reproducción") },
        text = {
            Column {
                TextButton(
                    onClick = { showCreate = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ Nueva lista") }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider()
                }
                playlists.forEach { pl ->
                    TextButton(
                        onClick = { PlaylistManager.addSong(pl.name, songId); onDismiss() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(pl.name) }
                }
            }
        }
    )
}

@Composable
private fun AlbumGrid(albums: List<AlbumInfo>, onClick: (AlbumInfo) -> Unit) {
    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            top = 12.dp,
            end = 12.dp,
            bottom = 12.dp + bottomBarPad
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(albums, key = { it.name + it.artist }) { album ->
            Column(
                modifier = Modifier.clickable { onClick(album) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AlbumArtThumbnail(songId = album.representativeSongId, size = 140.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    album.name, maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    album.artist, maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ArtistAvatar(
    artistName: String,
    representativeSongId: Long,
    size: Dp
) {
    val customImages by ArtistImageManager.customImages.collectAsState()
    val customPath = customImages[artistName]
    var bitmap by remember(customPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(customPath) {
        bitmap = if (customPath != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    android.graphics.BitmapFactory.decodeFile(customPath)?.asImageBitmap()
                }.getOrNull()
            }
        } else {
            null
        }
    }

    if (bitmap != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        AlbumArtThumbnail(songId = representativeSongId, size = size, pixels = 128)
    }
}

@Composable
private fun ArtistList(
    artists: List<ArtistInfo>,
    onClick: (ArtistInfo) -> Unit,
    onPickImage: (String) -> Unit
) {
    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 4.dp,
            top = 4.dp,
            end = 4.dp,
            bottom = 4.dp + bottomBarPad
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(artists, key = { it.name }) { artist ->
            var menuExpanded by remember { mutableStateOf(false) }
            val customImages by ArtistImageManager.customImages.collectAsState()
            val hasCustomImage = customImages.containsKey(artist.name)

            ListItem(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(artist) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    ArtistAvatar(
                        artistName = artist.name,
                        representativeSongId = artist.representativeSongId,
                        size = 48.dp
                    )
                },
                headlineContent = { Text(artist.name, maxLines = 1) },
                supportingContent = {
                    Text("${artist.albumCount} álbumes · ${artist.songs.size} canciones", maxLines = 1)
                },
                trailingContent = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(PlayerIcons.MoreVert, contentDescription = "Opciones")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = liquidGlassMenuContainerColor(),
                            shape = RoundedCornerShape(16.dp),
                            border = liquidGlassBorder()
                        ) {
                            DropdownMenuItem(
                                text = { Text("Cambiar foto del artista") },
                                onClick = {
                                    menuExpanded = false
                                    onPickImage(artist.name)
                                }
                            )
                            if (hasCustomImage) {
                                DropdownMenuItem(
                                    text = { Text("Restaurar foto predeterminada") },
                                    onClick = {
                                        menuExpanded = false
                                        ArtistImageManager.removeCustomImage(artist.name)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun FolderArtThumbnail(
    songs: List<Song>,
    size: Dp
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val sampleSongs = remember(songs) { songs.take(4) }
    var bitmaps by remember(sampleSongs) { mutableStateOf<List<ImageBitmap>>(emptyList()) }

    LaunchedEffect(sampleSongs) {
        if (!isInspection) {
            bitmaps = withContext(Dispatchers.IO) {
                sampleSongs.mapNotNull { song ->
                    runCatching {
                        val uri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                        )
                        context.contentResolver.loadThumbnail(uri, Size(128, 128), null)
                            .asImageBitmap()
                    }.getOrNull()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmaps.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Image(bitmaps[0], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                        Image(bitmaps[1], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Image(bitmaps[2], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                        Image(bitmaps[3], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            bitmaps.size == 3 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Image(bitmaps[0], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                        Image(bitmaps[1], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    Image(bitmaps[2], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxWidth().fillMaxHeight(0.5f))
                }
            }
            bitmaps.size == 2 -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Image(bitmaps[0], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                    Image(bitmaps[1], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
            bitmaps.size == 1 -> {
                Image(bitmaps[0], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            else -> {
                Icon(
                    PlayerIcons.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun FolderList(folders: List<FolderInfo>, onClick: (FolderInfo) -> Unit) {
    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 4.dp,
            top = 4.dp,
            end = 4.dp,
            bottom = 4.dp + bottomBarPad
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(folders, key = { it.path }) { folder ->
            ListItem(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(folder) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    FolderArtThumbnail(songs = folder.songs, size = 48.dp)
                },
                headlineContent = { Text(folder.name, maxLines = 1) },
                trailingContent = {
                    Text("${folder.songs.size} canciones", style = MaterialTheme.typography.bodySmall)
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun FolderListPreview() {
    val sampleFolders = listOf(
        FolderInfo("Música", "/storage/emulated/0/Music", listOf(Song(1L, "Canción 1", "Artista 1", "Álbum 1", 200000L, null, android.net.Uri.EMPTY))),
        FolderInfo("Descargas", "/storage/emulated/0/Download", listOf(Song(2L, "Canción 2", "Artista 2", "Álbum 2", 180000L, null, android.net.Uri.EMPTY)))
    )
    MiFiTheme {
        FolderList(folders = sampleFolders, onClick = {})
    }
}

@Composable
private fun PlaylistCover(
    playlistName: String,
    representativeSongId: Long?,
    size: Dp
) {
    val customImages by PlaylistImageManager.customImages.collectAsState()
    val customPath = customImages[playlistName]
    var bitmap by remember(customPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(customPath) {
        bitmap = if (customPath != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    android.graphics.BitmapFactory.decodeFile(customPath)?.asImageBitmap()
                }.getOrNull()
            }
        } else {
            null
        }
    }

    if (bitmap != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else if (representativeSongId != null) {
        AlbumArtThumbnail(songId = representativeSongId, size = size, pixels = 512)
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                PlayerIcons.Queue,
                contentDescription = null,
                modifier = Modifier.size(size / 2),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PlaylistSection(
    playlists: List<Playlist> = PlaylistManager.playlists.collectAsState().value,
    onOpenPlaylist: (Playlist) -> Unit,
    onPickPlaylistCover: (String) -> Unit
) {
    var playlistToRename by remember { mutableStateOf<String?>(null) }
    val customImages by PlaylistImageManager.customImages.collectAsState()

    if (playlistToRename != null) {
        RenamePlaylistDialog(
            oldName = playlistToRename!!,
            onDismiss = { playlistToRename = null },
            onRename = { newName ->
                PlaylistManager.rename(playlistToRename!!, newName)
                playlistToRename = null
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (playlists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Aún no tienes listas de reproducción.\nToca el botón '+' abajo para crear una.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val bottomBarPad = LocalBottomBarContentPadding.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    top = 4.dp,
                    end = 4.dp,
                    bottom = 4.dp + bottomBarPad
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(playlists, key = { it.name }) { playlist ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    val firstSongId = playlist.songIds.firstOrNull()
                    val customCoverPath = customImages[playlist.name]
                    var coverBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

                    LaunchedEffect(customCoverPath) {
                        coverBitmap = if (customCoverPath != null) {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    android.graphics.BitmapFactory.decodeFile(customCoverPath)?.asImageBitmap()
                                }.getOrNull()
                            }
                        } else {
                            null
                        }
                    }

                    ListItem(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenPlaylist(playlist) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            if (coverBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Image(
                                        bitmap = coverBitmap!!,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else if (firstSongId != null) {
                                AlbumArtThumbnail(songId = firstSongId, size = 48.dp)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        PlayerIcons.Queue,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        headlineContent = { Text(playlist.name, maxLines = 1) },
                        supportingContent = { Text("${playlist.songIds.size} canciones") },
                        trailingContent = {
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(PlayerIcons.MoreVert, contentDescription = "Opciones")
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = liquidGlassMenuContainerColor(),
                                    shape = RoundedCornerShape(16.dp),
                                    border = liquidGlassBorder()
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Cambiar nombre") },
                                        onClick = {
                                            menuExpanded = false
                                            playlistToRename = playlist.name
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cambiar carátula") },
                                        onClick = {
                                            menuExpanded = false
                                            onPickPlaylistCover(playlist.name)
                                        }
                                    )
                                    if (customCoverPath != null) {
                                        DropdownMenuItem(
                                            text = { Text("Restaurar carátula predeterminada") },
                                            onClick = {
                                                menuExpanded = false
                                                PlaylistImageManager.removeCustomImage(playlist.name)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Eliminar") },
                                        onClick = {
                                            menuExpanded = false
                                            PlaylistManager.delete(playlist.name)
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre de la lista") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun RenamePlaylistDialog(oldName: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(oldName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar lista") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre de la lista") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name) }, enabled = name.isNotBlank() && (name != oldName)) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun DetailScreen(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    representativeSongId: Long? = null,
    artistNameForAvatar: String? = null,
    playlistNameForCover: String? = null,
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onPickPlaylistCover: ((String) -> Unit)? = null,
    onRemovePlaylistCover: ((String) -> Unit)? = null,
    hasCustomCover: Boolean = false
) {
    var sortOption by remember { mutableStateOf(SongSortOption.TRACK_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val sortedSongs = remember(songs, sortOption) { songs.applySort(sortOption) }

    val themeMode by ThemeManager.mode.collectAsState()
    val isStandardTheme = themeMode == ThemeMode.DARK || themeMode == ThemeMode.LIGHT || themeMode == ThemeMode.SYSTEM

    val thumbnailArt = rememberSongThumbnail(representativeSongId)
    val dominantColor = rememberDominantColor(thumbnailArt)
    val headerBackgroundBrush = if (isStandardTheme) {
        Brush.verticalGradient(
            colors = listOf(
                dominantColor.copy(alpha = 0.45f),
                dominantColor.copy(alpha = 0.12f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(headerBackgroundBrush)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (playlistNameForCover != null && onPickPlaylistCover != null) {
                var coverMenuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { coverMenuExpanded = true }) {
                        Icon(PlayerIcons.MoreVert, contentDescription = "Opciones de carátula")
                    }
                    DropdownMenu(
                        expanded = coverMenuExpanded,
                        onDismissRequest = { coverMenuExpanded = false },
                        containerColor = liquidGlassMenuContainerColor(),
                        shape = RoundedCornerShape(16.dp),
                        border = liquidGlassBorder()
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cambiar carátula") },
                            onClick = {
                                coverMenuExpanded = false
                                onPickPlaylistCover(playlistNameForCover)
                            }
                        )
                        if (hasCustomCover && onRemovePlaylistCover != null) {
                            DropdownMenuItem(
                                text = { Text("Restaurar carátula predeterminada") },
                                onClick = {
                                    coverMenuExpanded = false
                                    onRemovePlaylistCover(playlistNameForCover)
                                }
                            )
                        }
                    }
                }
            }
            Box {
                IconButton(onClick = { sortMenuExpanded = true }) {
                    Icon(PlayerIcons.Sort, contentDescription = "Filtrar y ordenar")
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    containerColor = liquidGlassMenuContainerColor(),
                    shape = RoundedCornerShape(16.dp),
                    border = liquidGlassBorder()
                ) {
                    val options = listOf(
                        SongSortOption.TRACK_ASC,
                        SongSortOption.TITLE_ASC,
                        SongSortOption.TITLE_DESC,
                        SongSortOption.DURATION_ASC,
                        SongSortOption.DURATION_DESC
                    )
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            trailingIcon = { if (option == sortOption) Text("✓") },
                            onClick = {
                                sortOption = option
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        val listState = rememberLazyListState()
        val bottomBarPad = LocalBottomBarContentPadding.current

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 4.dp,
                top = 4.dp,
                end = 4.dp,
                bottom = 4.dp + bottomBarPad
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Item 0: Banner integrado dentro de la lista con degradado difuminado desde la parte superior
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artistNameForAvatar != null) {
                            ArtistAvatar(
                                artistName = artistNameForAvatar,
                                representativeSongId = representativeSongId ?: 0L,
                                size = 160.dp
                            )
                        } else if (playlistNameForCover != null) {
                            PlaylistCover(
                                playlistName = playlistNameForCover,
                                representativeSongId = representativeSongId,
                                size = 160.dp
                            )
                        } else if (representativeSongId != null) {
                            AlbumArtThumbnail(songId = representativeSongId, size = 160.dp, pixels = 512)
                        } else {
                            Icon(
                                PlayerIcons.Queue,
                                contentDescription = null,
                                modifier = Modifier.size(80.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (subtitle.isNotBlank()) "$subtitle · ${songs.size} canciones" else "${songs.size} canciones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { if (sortedSongs.isNotEmpty()) onPlaySongs(sortedSongs, 0) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(PlayerIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reproducir todo")
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            itemsIndexed(sortedSongs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isFavorite = song.id in favorites,
                    isCurrent = song.id == currentPlayingId,
                    onClick = { onPlaySongs(sortedSongs, index) },
                    onToggleFavorite = { FavoritesManager.toggle(song.id) },
                    onPlayNext = { onAddNext(song) },
                    onAddToEnd = { onAddToEnd(song) },
                    onDelete = { onDelete(song) }
                )
            }
        }
    }
}

@Composable
private fun HistorySection(
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onOpenStats: () -> Unit
) {
    val recentIds by ListeningHistoryManager.recentSongIds.collectAsState()
    val playEvents by ListeningHistoryManager.playEvents.collectAsState()
    val recentSongs = remember(recentIds, songs) {
        recentIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
    }

    val (topSongPair, topArtistPair) = remember(playEvents, songs) {
        ListeningHistoryManager.getCurrentWeekTop(songs)
    }
    val monthlySummaries = remember(playEvents, songs) {
        ListeningHistoryManager.getMonthlySummaries(songs)
    }

    var showMonthlyDialog by remember { mutableStateOf(false) }

    if (showMonthlyDialog) {
        AlertDialog(
            onDismissRequest = { showMonthlyDialog = false },
            title = { Text("Resumen Mensual (4 Semanas)") },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(400.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (monthlySummaries.isEmpty()) {
                        item {
                            Text("No hay datos mensuales aún.", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        items(monthlySummaries) { month ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(month.monthName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(4.dp))
                                month.weeks.forEach { week ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("Semana ${week.weekNumberInMonth} (${week.startDate} - ${week.endDate})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            Spacer(Modifier.height(4.dp))
                                            Text("🎵 Top Canción: ${week.topSong?.title ?: "Ninguna"} (${week.songPlays} reproducciones)", style = MaterialTheme.typography.bodySmall)
                                            Text("🎤 Top Artista: ${week.topArtist ?: "Ninguno"} (${week.artistPlays} reproducciones)", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMonthlyDialog = false }) { Text("Cerrar") }
            }
        )
    }

    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = 16.dp + bottomBarPad
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Historial y Rankings",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (monthlySummaries.isNotEmpty()) {
                    TextButton(onClick = { showMonthlyDialog = true }) {
                        Text("Ver Meses")
                    }
                }
                if (recentSongs.isNotEmpty()) {
                    TextButton(onClick = { ListeningHistoryManager.clearHistory() }) {
                        Text("Borrar")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "🏆 Tu Top de la Semana",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        ) {
                            Text("Canción más escuchada", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            val topSong = topSongPair.first
                            if (topSong != null) {
                                AlbumArtThumbnail(songId = topSong.id, size = 80.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(topSong.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, textAlign = TextAlign.Center)
                                Text(topSong.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center)
                                Text("${topSongPair.second} reproducciones", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(PlayerIcons.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Sin datos aún", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        ) {
                            Text("Artista más escuchado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            val topArtist = topArtistPair.first
                            val representativeSong = topArtist?.let { artistName -> songs.firstOrNull { it.artist.equals(artistName, ignoreCase = true) } }
                            if (topArtist != null && representativeSong != null) {
                                ArtistAvatar(artistName = topArtist, representativeSongId = representativeSong.id, size = 80.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(topArtist, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, textAlign = TextAlign.Center)
                                Text("Artista", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center)
                                Text("${topArtistPair.second} reproducciones", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(PlayerIcons.Artist, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Sin datos aún", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onOpenStats,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Icon(PlayerIcons.Album, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ver MiFi Wrapped (Estadísticas Completas)")
            }
        }

        item {
            Text(
                "Escuchadas recientemente",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (recentSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Aún no tienes historial de reproducción.\nLas canciones que escuches aparecerán aquí.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            itemsIndexed(recentSongs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isFavorite = song.id in favorites,
                    isCurrent = song.id == currentPlayingId,
                    onClick = { onPlaySongs(recentSongs, index) },
                    onToggleFavorite = { FavoritesManager.toggle(song.id) },
                    onPlayNext = { onAddNext(song) },
                    onAddToEnd = { onAddToEnd(song) },
                    onDelete = { onDelete(song) }
                )
            }
        }
    }
}

private data class LibraryTabItem(
    val tab: LibraryTab,
    val label: String,
    val icon: ImageVector
)

@Composable
fun LibraryTabRow(
    selectedTab: LibraryTab,
    onTabSelected: (LibraryTab) -> Unit,
    onClose: () -> Unit = {}
) {
    val tabs = remember {
        listOf(
            LibraryTabItem(LibraryTab.CANCIONES, "Canciones", PlayerIcons.MusicNote),
            LibraryTabItem(LibraryTab.ALBUMES, "Álbum", PlayerIcons.Album),
            LibraryTabItem(LibraryTab.ARTISTAS, "Artista", PlayerIcons.Artist),
            LibraryTabItem(LibraryTab.CARPETAS, "Carpetas", PlayerIcons.Folder),
            LibraryTabItem(LibraryTab.FAVORITOS, "Favoritos", PlayerIcons.Favorite),
            LibraryTabItem(LibraryTab.PLAYLIST, "Playlist", PlayerIcons.Queue),
            LibraryTabItem(LibraryTab.HISTORIAL, "Historial", PlayerIcons.History)
        )
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedTab) {
        val index = tabs.indexOfFirst { it.tab == selectedTab }
        if (index >= 0) {
            scope.launch {
                listState.animateScrollToItem(index)
            }
        }
    }

    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 14.dp
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val isDark = colorScheme.background.luminance() < 0.5f
        val activeColor = colorScheme.primary
        val inactiveColor = colorScheme.onSurface.copy(alpha = 0.85f)
        val activeBg = colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.16f)
        val activeBorder = colorScheme.primary.copy(alpha = if (isDark) 0.45f else 0.35f)

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                state = listState,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(tabs) { _, item ->
                    val selected = item.tab == selectedTab

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) activeBg else Color.Transparent)
                            .then(
                                if (selected) Modifier.border(1.dp, activeBorder, CircleShape)
                                else Modifier
                            )
                            .clickable {
                                onTabSelected(item.tab)
                                onClose()
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(24.dp),
                                tint = if (selected) activeColor else inactiveColor
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                color = if (selected) activeColor else inactiveColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Icon(
                    imageVector = PlayerIcons.Close,
                    contentDescription = "Cerrar",
                    tint = colorScheme.onSurface.copy(alpha = 0.80f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Preview(name = "Menú Desplegable (Oscuro)", showBackground = true)
@Composable
fun LibraryTabRowPreview() {
    MiFiTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            var selected by remember { mutableStateOf(LibraryTab.CANCIONES) }
            LibraryTabRow(selectedTab = selected, onTabSelected = { selected = it })
        }
    }
}

@Preview(name = "Menú Desplegable (Claro)", showBackground = true)
@Composable
fun LibraryTabRowLightPreview() {
    MiFiTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            var selected by remember { mutableStateOf(LibraryTab.CANCIONES) }
            LibraryTabRow(selectedTab = selected, onTabSelected = { selected = it })
        }
    }
}

@Preview(name = "Playlist Section Preview", showBackground = true)
@Composable
fun PlaylistSectionPreview() {
    MiFiTheme {
        val samplePlaylists = listOf(
            Playlist("Favoritas del Rock", listOf(1L, 2L)),
            Playlist("Clásicos Inolvidables", listOf(3L))
        )
        Surface(modifier = Modifier.fillMaxSize()) {
            PlaylistSection(
                playlists = samplePlaylists,
                onOpenPlaylist = {},
                onPickPlaylistCover = {}
            )
        }
    }
}

@Preview(name = "DetailScreen / Folder Preview", showBackground = true)
@Composable
fun DetailScreenPreview() {
    val sampleSongs = listOf(
        Song(1L, "Canción de Prueba 1", "Artista 1", "Álbum 1", 210000L, null, android.net.Uri.EMPTY, 0L, "/storage/emulated/0/Music", "", 1),
        Song(2L, "Canción de Prueba 2", "Artista 1", "Álbum 1", 195000L, null, android.net.Uri.EMPTY, 0L, "/storage/emulated/0/Music", "", 2)
    )
    MiFiTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            DetailScreen(
                title = "Música",
                subtitle = "/storage/emulated/0/Music",
                representativeSongId = 1L,
                artistNameForAvatar = null,
                songs = sampleSongs,
                favorites = emptySet(),
                currentPlayingId = 1L,
                onBack = {},
                onPlaySongs = { _, _ -> },
                onAddNext = {},
                onAddToEnd = {},
                onDelete = {}
            )
        }
    }
}

@Preview(name = "Create Playlist Dialog Preview", showBackground = true)
@Composable
fun CreatePlaylistDialogPreview() {
    MiFiTheme {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            CreatePlaylistDialog(onDismiss = {}, onCreate = {})
        }
    }
}

@Preview(name = "Playlist Detail Preview", showBackground = true)
@Composable
fun PlaylistDetailPreview() {
    val sampleSongs = listOf(
        Song(1L, "Canción Rock 1", "Banda Rock", "Álbum Rock", 240000L, null, android.net.Uri.EMPTY, 0L, "", "", 1),
        Song(2L, "Canción Rock 2", "Banda Rock", "Álbum Rock", 210000L, null, android.net.Uri.EMPTY, 0L, "", "", 2)
    )
    MiFiTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            DetailScreen(
                title = "Favoritas del Rock",
                subtitle = "Lista de reproducción",
                representativeSongId = 1L,
                artistNameForAvatar = null,
                playlistNameForCover = "Favoritas del Rock",
                songs = sampleSongs,
                favorites = setOf(1L),
                currentPlayingId = 1L,
                onBack = {},
                onPlaySongs = { _, _ -> },
                onAddNext = {},
                onAddToEnd = {},
                onDelete = {},
                hasCustomCover = false
            )
        }
    }
}