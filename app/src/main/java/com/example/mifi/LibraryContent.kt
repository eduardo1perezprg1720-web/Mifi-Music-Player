package com.example.mifi

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.mifi.ui.theme.MiFiTheme
import kotlinx.coroutines.launch

enum class LibraryTab {
    CANCIONES,
    ALBUMES,
    FAVORITOS,
    BIBLIOTECA,
    ARTISTAS,
    CARPETAS,
    PLAYLIST,
    HISTORIAL,
}

private sealed class LibraryDestination {
    object Tabs : LibraryDestination()
    data class AlbumDetail(val album: AlbumInfo) : LibraryDestination()
    data class ArtistDetail(val artist: ArtistInfo) : LibraryDestination()
    data class FolderDetail(val folder: FolderInfo) : LibraryDestination()
    data class PlaylistDetail(val playlist: Playlist) : LibraryDestination()
    object ListeningStats : LibraryDestination()
}

private fun List<Song>.matching(q: String): List<Song> =
    if (q.isEmpty()) this else filter { song ->
        song.title.contains(q, ignoreCase = true) ||
            song.artist.contains(q, ignoreCase = true) ||
            song.album.contains(q, ignoreCase = true)
    }

@Composable
fun LibraryContent(
    modifier: Modifier = Modifier,
    songs: List<Song>,
    selectedTab: LibraryTab,
    currentPlayingId: Long?,
    query: String,
    sortOption: SongSortOption,
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onPickArtistImage: (String) -> Unit,
    onPickPlaylistCover: (String) -> Unit,
    onDetailActiveChanged: (Boolean) -> Unit = {},
    onTabSelected: (LibraryTab) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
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
                onDelete = onDelete,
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
                onDelete = onDelete,
            )
            return
        }
        is LibraryDestination.PlaylistDetail -> {
            val playlistSongs = remember(dest.playlist, songs) {
                dest.playlist.songIds.mapNotNull { id -> songs.firstOrNull { song -> song.id == id } }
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
                onDelete = { PlaylistManager.removeSong(dest.playlist.name, it.id) },
                onPickPlaylistCover = onPickPlaylistCover,
                onRemovePlaylistCover = { name -> PlaylistImageManager.removeCustomImage(name) },
                hasCustomCover = hasCustomCover,
            )
            return
        }
        is LibraryDestination.ListeningStats -> {
            ListeningStatsScreen(songs = songs) {
                destination = LibraryDestination.Tabs
            }
            return
        }
        LibraryDestination.Tabs -> Unit
    }

    Box(modifier = modifier.fillMaxSize()) {
        val q = query.trim()

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = 280),
                        initialOffsetX = { if (forward) it / 3 else -it / 3 },
                    ) + fadeIn(animationSpec = tween(durationMillis = 220))
                ).togetherWith(
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = 220),
                        targetOffsetX = { if (forward) -it / 3 else it / 3 },
                    ) + fadeOut(animationSpec = tween(durationMillis = 180))
                ).using(SizeTransform(clip = false))
            },
            label = "LibraryTabTransition",
        ) { tab ->
            when (tab) {
                LibraryTab.BIBLIOTECA -> {
                    LibraryBrowserView(onTabSelected = onTabSelected)
                }
                LibraryTab.CANCIONES -> {
                val filtered = remember(songs, q, sortOption) {
                    songs.matching(q).applySort(sortOption)
                }
                SongList(
                    filtered,
                    favorites,
                    currentPlayingId = currentPlayingId,
                    onClick = { index -> onPlaySongs(filtered, index, "Música") },
                    onAddNext = onAddNext,
                    onAddToEnd = onAddToEnd,
                    onDelete = onDelete,
                )
                }
                LibraryTab.ALBUMES -> {
                val filtered = remember(albums, q) {
                    if (q.isEmpty()) albums else albums.filter {
                        it.name.contains(q, ignoreCase = true) ||
                            it.artist.contains(q, ignoreCase = true)
                    }
                }
                AlbumGrid(filtered, onClick = { album -> destination = LibraryDestination.AlbumDetail(album) })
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
                    onPickImage = onPickArtistImage,
                )
                }
                LibraryTab.CARPETAS -> {
                val filtered = remember(folders, q) {
                    if (q.isEmpty()) folders else folders.filter {
                        it.name.contains(q, ignoreCase = true) ||
                            it.path.contains(q, ignoreCase = true)
                    }
                }
                FolderList(filtered, onClick = { folder -> destination = LibraryDestination.FolderDetail(folder) })
                }
                LibraryTab.FAVORITOS -> {
                val favoriteSongs = remember(songs, favorites) { songs.filter { it.id in favorites } }
                val filtered = remember(favoriteSongs, q, sortOption) {
                    favoriteSongs.matching(q).applySort(sortOption)
                }
                if (favoriteSongs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Aún no tienes favoritos.\nToca los tres puntos de una canción o el corazón en la pantalla de reproducción.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    SongList(
                        filtered,
                        favorites,
                        currentPlayingId = currentPlayingId,
                        onClick = { index -> onPlaySongs(filtered, index, "Favoritos") },
                        onAddNext = onAddNext,
                        onAddToEnd = onAddToEnd,
                        onDelete = onDelete,
                    )
                }
                    }
                    LibraryTab.PLAYLIST -> {
                PlaylistSection(
                    onOpenPlaylist = { playlist -> destination = LibraryDestination.PlaylistDetail(playlist) },
                    onPickPlaylistCover = onPickPlaylistCover,
                    onCreatePlaylist = onCreatePlaylist,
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
                ) { destination = LibraryDestination.ListeningStats }
                }
            }
        }
    }
}

@Composable
private fun LibraryBrowserView(
    onTabSelected: (LibraryTab) -> Unit,
) {
    val options = listOf(
        LibraryTabItem(LibraryTab.ARTISTAS, "Artistas", PlayerIcons.Artist),
        LibraryTabItem(LibraryTab.PLAYLIST, "Playlists", PlayerIcons.Queue),
        LibraryTabItem(LibraryTab.CARPETAS, "Carpetas", PlayerIcons.Folder),
        LibraryTabItem(LibraryTab.HISTORIAL, "Historial", PlayerIcons.History),
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        val isTablet = maxWidth >= 600.dp
        val contentMaxWidth = if (isTablet) 920.dp else maxWidth
        Column(
            modifier = Modifier
                .widthIn(max = contentMaxWidth)
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.Top,
        ) {
            Text(
                text = "Biblioteca",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            LazyVerticalGrid(
                columns = if (isTablet) GridCells.Fixed(4) else GridCells.Adaptive(minSize = 150.dp),
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 16.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTablet) 16.dp else 12.dp),
            ) {
                items(options) { item ->
                    Surface(
                        onClick = { onTabSelected(item.tab) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 2.dp,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isTablet) 140.dp else 112.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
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
    onDelete: (Song) -> Unit,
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
                bottom = 4.dp + bottomBarPad,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    .padding(bottom = bottomBarPad),
            )
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    isFavorite: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToEnd: () -> Unit,
    onSongUpdated: () -> Unit = {},
    onDelete: () -> Unit,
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
            onSongUpdated = onSongUpdated,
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
        content = {
            Text(
                song.title,
                maxLines = 1,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Unspecified,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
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
                        modifier = Modifier.size(18.dp),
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
                        border = liquidGlassBorder(),
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos") },
                            onClick = { onToggleFavorite(); menuExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir a lista de reproducción") },
                            onClick = { showAddToPlaylist = true; menuExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Editar información") },
                            onClick = { showTagEditor = true; menuExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Reproducir a continuación") },
                            onClick = { onPlayNext(); menuExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir al final de la cola") },
                            onClick = { onAddToEnd(); menuExpanded = false },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Eliminar de mi teléfono",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = { onDelete(); menuExpanded = false },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun HistorySection(
    songs: List<Song>,
    favorites: Set<Long>,
    currentPlayingId: Long?,
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onOpenStats: () -> Unit,
) {
    val recentIds by ListeningHistoryManager.recentSongIds.collectAsState()
    val playEvents by ListeningHistoryManager.playEvents.collectAsState()
    val recentSongs = remember(recentIds, songs) {
        recentIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
    }

    val weeklyTops = remember(playEvents, songs) {
        ListeningHistoryManager.getCurrentWeekTop(songs)
    }
    val topSongPair = weeklyTops.first
    val topArtistPair = weeklyTops.second
    val monthlySummaries = remember(playEvents, songs) {
        ListeningHistoryManager.getMonthlySummaries(songs)
    }

    var showMonthlyDialog by remember { mutableStateOf(value = false) }

    if (showMonthlyDialog) {
        AlertDialog(
            onDismissRequest = { showMonthlyDialog = false },
            title = { Text("Resumen Mensual (4 Semanas)") },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(400.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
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
            },
        )
    }

    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = 16.dp + bottomBarPad,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Historial y Rankings",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "🏆 Tu Top de la Semana",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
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
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(PlayerIcons.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Sin datos aún", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        ) {
                            Text("Artista más escuchado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            val topArtist = topArtistPair.first
                            val representativeSong = topArtist?.let { artistName -> songs.firstOrNull { it.artist.equals(artistName, ignoreCase = true) } }
                            if ((topArtist != null) && (representativeSong != null)) {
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
                                    contentAlignment = Alignment.Center,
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
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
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
                fontWeight = FontWeight.Bold,
            )
        }

        if (recentSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Aún no tienes historial de reproducción.\nLas canciones que escuches aparecerán aquí.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            itemsIndexed(recentSongs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isFavorite = song.id in favorites,
                    isCurrent = song.id == currentPlayingId,
                    onClick = { onPlaySongs(recentSongs, index, "Historial") },
                    onToggleFavorite = { FavoritesManager.toggle(song.id) },
                    onPlayNext = { onAddNext(song) },
                    onAddToEnd = { onAddToEnd(song) },
                ) {
                    onDelete(song)
                }
            }
        }
    }
}

private data class LibraryTabItem(
    val tab: LibraryTab,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun LibraryTabRow(
    selectedTab: LibraryTab,
    onTabSelected: (LibraryTab) -> Unit,
    onClose: () -> Unit = {},
) {
    val tabs = remember {
        listOf(
            LibraryTabItem(LibraryTab.CANCIONES, "Canciones", PlayerIcons.MusicNote),
            LibraryTabItem(LibraryTab.ALBUMES, "Álbum", PlayerIcons.Album),
            LibraryTabItem(LibraryTab.FAVORITOS, "Favoritos", PlayerIcons.Favorite),
            LibraryTabItem(LibraryTab.BIBLIOTECA, "Biblioteca", PlayerIcons.Folder),
        )
    }
    val libraryActive = selectedTab in setOf(
        LibraryTab.BIBLIOTECA,
        LibraryTab.ARTISTAS,
        LibraryTab.CARPETAS,
        LibraryTab.PLAYLIST,
        LibraryTab.HISTORIAL,
    )

    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 14.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val isDark = colorScheme.background.luminance() < 0.5f
        val activeColor = colorScheme.primary
        val inactiveColor = colorScheme.onSurface.copy(alpha = 0.85f)
        val activeBg = colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.16f)
        val activeBorder = colorScheme.primary.copy(alpha = if (isDark) 0.45f else 0.35f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEach { item ->
                val selected = if (item.tab == LibraryTab.BIBLIOTECA) libraryActive else item.tab == selectedTab
                val selectedScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = tween(durationMillis = 220),
                    label = "LibraryTabScale",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) activeColor else inactiveColor,
                    animationSpec = tween(durationMillis = 220),
                    label = "LibraryTabIconColor",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) activeColor else inactiveColor,
                    animationSpec = tween(durationMillis = 220),
                    label = "LibraryTabTextColor",
                )
                val itemBackground by animateColorAsState(
                    targetValue = if (selected) activeBg else Color.Transparent,
                    animationSpec = tween(durationMillis = 220),
                    label = "LibraryTabBackground",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .graphicsLayer {
                            scaleX = selectedScale
                            scaleY = selectedScale
                        }
                        .background(itemBackground)
                        .then(
                            if (selected) Modifier.border(1.dp, activeBorder, CircleShape)
                            else Modifier,
                        )
                        .clickable {
                            onTabSelected(if (item.tab == LibraryTab.BIBLIOTECA) LibraryTab.BIBLIOTECA else item.tab)
                            onClose()
                        }
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            modifier = Modifier.size(22.dp),
                            tint = iconTint,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            color = textColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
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
            contentAlignment = Alignment.Center,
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
            contentAlignment = Alignment.Center,
        ) {
            var selected by remember { mutableStateOf(LibraryTab.CANCIONES) }
            LibraryTabRow(selectedTab = selected, onTabSelected = { selected = it })
        }
    }
}
