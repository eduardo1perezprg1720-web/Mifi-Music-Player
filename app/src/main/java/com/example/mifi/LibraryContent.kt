package com.example.mifi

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class LibraryTab { CANCIONES, ALBUMES, ARTISTAS, CARPETAS, FAVORITOS, PLAYLIST }

private sealed class LibraryDestination {
    object Tabs : LibraryDestination()
    data class AlbumDetail(val album: AlbumInfo) : LibraryDestination()
    data class ArtistDetail(val artist: ArtistInfo) : LibraryDestination()
    data class FolderDetail(val folder: FolderInfo) : LibraryDestination()
}

private fun List<Song>.matching(q: String): List<Song> =
    if (q.isEmpty()) this else filter {
        it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
    }

@Composable
fun LibraryContent(
    modifier: Modifier = Modifier,
    songs: List<Song>,
    selectedTab: LibraryTab,
    onTabSelected: (LibraryTab) -> Unit,
    currentPlayingId: Long?,
    query: String,
    sortOption: SongSortOption,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit
) {
    var destination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.Tabs) }
    val favorites by FavoritesManager.ids.collectAsState()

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
                songs = dest.album.songs,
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
        is LibraryDestination.ArtistDetail -> {
            DetailScreen(
                modifier = modifier,
                title = dest.artist.name,
                subtitle = "${dest.artist.songs.size} canciones",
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
                subtitle = dest.folder.path,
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
        LibraryDestination.Tabs -> Unit
    }

    Column(modifier = modifier.fillMaxSize()) {
        LibraryTabRow(selectedTab = selectedTab, onTabSelected = onTabSelected)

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
                ArtistList(filtered) { artist -> destination = LibraryDestination.ArtistDetail(artist) }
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
                    songs = songs,
                    favorites = favorites,
                    currentPlayingId = currentPlayingId,
                    onPlaySongs = onPlaySongs,
                    onAddNext = onAddNext,
                    onAddToEnd = onAddToEnd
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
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
                onDelete = { onDelete(song) }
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
    var menuExpanded by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(songId = song.id, onDismiss = { showAddToPlaylist = false })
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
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
private fun AddToPlaylistDialog(songId: Long, onDismiss: () -> Unit) {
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
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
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
private fun ArtistList(artists: List<ArtistInfo>, onClick: (ArtistInfo) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(artists, key = { it.name }) { artist ->
            ListItem(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(artist) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(artist.name, maxLines = 1) },
                supportingContent = {
                    Text("${artist.albumCount} álbumes · ${artist.songs.size} canciones", maxLines = 1)
                }
            )
        }
    }
}

@Composable
private fun FolderList(folders: List<FolderInfo>, onClick: (FolderInfo) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(folders, key = { it.path }) { folder ->
            ListItem(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(folder) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(folder.name, maxLines = 1) },
                supportingContent = {
                    Text(folder.path, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Text("${folder.songs.size} canciones", style = MaterialTheme.typography.bodySmall)
                }
            )
        }
    }
}

@Composable
private fun PlaylistSection(
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit
) {
    val playlists by PlaylistManager.playlists.collectAsState()
    var selected by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { name: String -> PlaylistManager.create(name); showCreate = false }
        )
    }

    val current = selected
    if (current == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Playlist",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showCreate = true }) {
                    Icon(PlayerIcons.Add, contentDescription = "Nueva lista")
                }
            }
            HorizontalDivider()
            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Aún no tienes playlists.\nToca + para crear una.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(playlists, key = { it.name }) { playlist ->
                        ListItem(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selected = playlist.name },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(playlist.name, maxLines = 1) },
                            supportingContent = { Text("${playlist.songIds.size} canciones") },
                            trailingContent = {
                                IconButton(onClick = { PlaylistManager.delete(playlist.name) }) {
                                    Icon(
                                        PlayerIcons.Close,
                                        contentDescription = "Eliminar lista"
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    } else {
        val playlist = playlists.firstOrNull { it.name == current }
        val playlistSongs = remember(playlist, songs) {
            playlist?.songIds?.mapNotNull { id -> songs.firstOrNull { it.id == id } }
                ?: emptyList()
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selected = null }) {
                    Icon(PlayerIcons.Back, contentDescription = "Volver")
                }
                Text(
                    current,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showCreate = true }) {
                    Icon(PlayerIcons.Add, contentDescription = "Nueva lista")
                }
            }
            HorizontalDivider()
            if (playlistSongs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Esta lista está vacía.\nAgrega canciones desde los tres puntos de cualquier canción.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                SongList(
                    playlistSongs,
                    favorites,
                    currentPlayingId = currentPlayingId,
                    onClick = { index -> onPlaySongs(playlistSongs, index) },
                    onAddNext = onAddNext,
                    onAddToEnd = onAddToEnd,
                    onDelete = { song -> PlaylistManager.removeSong(current, song.id) }
                )
            }
        }
    }
}

@Composable
private fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva lista de reproducción") },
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
private fun DetailScreen(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
        HorizontalDivider()
        SongList(
            songs,
            favorites,
            currentPlayingId = currentPlayingId,
            onClick = { index -> onPlaySongs(songs, index) },
            onAddNext = onAddNext,
            onAddToEnd = onAddToEnd,
            onDelete = onDelete
        )
    }
}

@Composable
private fun LibraryTabRow(selectedTab: LibraryTab, onTabSelected: (LibraryTab) -> Unit) {
    val tabs = listOf(
        LibraryTab.CANCIONES to "Canciones",
        LibraryTab.ALBUMES to "Álbumes",
        LibraryTab.ARTISTAS to "Artistas",
        LibraryTab.CARPETAS to "Carpetas",
        LibraryTab.FAVORITOS to "Favoritos",
        LibraryTab.PLAYLIST to "Playlist"
    )
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedTab) {
        val index = tabs.indexOfFirst { it.first == selectedTab }
        if (index >= 0) {
            scope.launch {
                listState.animateScrollToItem(index)
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(tabs) { index, (tab, label) ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable {
                        onTabSelected(tab)
                        scope.launch { listState.animateScrollToItem(index) }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}