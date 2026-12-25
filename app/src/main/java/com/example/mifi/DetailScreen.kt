package com.example.mifi

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlaylistCover(
    playlistName: String,
    representativeSongId: Long?,
    size: Dp,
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
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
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
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                PlayerIcons.Queue,
                contentDescription = null,
                modifier = Modifier.size(size / 2),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DetailScreen(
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
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onAddNext: (Song) -> Unit,
    onAddToEnd: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onPickPlaylistCover: ((String) -> Unit)? = null,
    onRemovePlaylistCover: ((String) -> Unit)? = null,
    hasCustomCover: Boolean = false,
) {
    var sortOption by remember { mutableStateOf(SongSortOption.TRACK_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(value = false) }
    val sortedSongs = remember(songs, sortOption) { songs.applySort(sortOption) }

    val themeMode by ThemeManager.mode.collectAsState()
    val isStandardTheme =
        (themeMode == ThemeMode.DARK) || (themeMode == ThemeMode.LIGHT) || (themeMode == ThemeMode.SYSTEM)

    val thumbnailArt = rememberSongThumbnail(representativeSongId)
    val dominantColor = rememberDominantColor(thumbnailArt)
    val headerBackgroundBrush = if (isStandardTheme) {
        Brush.verticalGradient(
            colors = listOf(
                dominantColor.copy(alpha = 0.45f),
                dominantColor.copy(alpha = 0.12f),
                Color.Transparent,
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent,
            ),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(headerBackgroundBrush),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(PlayerIcons.Back, contentDescription = "Volver")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if ((playlistNameForCover != null) && (onPickPlaylistCover != null)) {
                var coverMenuExpanded by remember { mutableStateOf(value = false) }
                Box {
                    IconButton(onClick = { coverMenuExpanded = true }) {
                        Icon(PlayerIcons.MoreVert, contentDescription = "Opciones de carátula")
                    }
                    DropdownMenu(
                        expanded = coverMenuExpanded,
                        onDismissRequest = { coverMenuExpanded = false },
                        containerColor = liquidGlassMenuContainerColor(),
                        shape = RoundedCornerShape(16.dp),
                        border = liquidGlassBorder(),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cambiar carátula") },
                            onClick = {
                                coverMenuExpanded = false
                                onPickPlaylistCover(playlistNameForCover)
                            },
                        )
                        if ((hasCustomCover) && (onRemovePlaylistCover != null)) {
                            DropdownMenuItem(
                                text = { Text("Restaurar carátula predeterminada") },
                                onClick = {
                                    coverMenuExpanded = false
                                    onRemovePlaylistCover(playlistNameForCover)
                                },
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
                    border = liquidGlassBorder(),
                ) {
                    val options = listOf(
                        SongSortOption.TRACK_ASC,
                        SongSortOption.TITLE_ASC,
                        SongSortOption.TITLE_DESC,
                        SongSortOption.DURATION_ASC,
                        SongSortOption.DURATION_DESC,
                    )
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            trailingIcon = { if (option == sortOption) Text("✓") },
                            onClick = {
                                sortOption = option
                                sortMenuExpanded = false
                            },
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
                bottom = 4.dp + bottomBarPad,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (artistNameForAvatar != null) {
                            ArtistAvatar(
                                artistName = artistNameForAvatar,
                                representativeSongId = representativeSongId ?: 0L,
                                size = 160.dp,
                            )
                        } else if (playlistNameForCover != null) {
                            PlaylistCover(
                                playlistName = playlistNameForCover,
                                representativeSongId = representativeSongId,
                                size = 160.dp,
                            )
                        } else if (representativeSongId != null) {
                            AlbumArtThumbnail(songId = representativeSongId, size = 160.dp, pixels = 512)
                        } else {
                            Icon(
                                PlayerIcons.Queue,
                                contentDescription = null,
                                modifier = Modifier.size(80.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (subtitle.isNotBlank()) "$subtitle · ${songs.size} canciones" else "${songs.size} canciones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { if (sortedSongs.isNotEmpty()) onPlaySongs(sortedSongs, 0, title) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(PlayerIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reproducir todo")
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            itemsIndexed(sortedSongs, key = ::detailSongKey) { index, song ->
                val songId = song.id
                SongRow(
                    song = song,
                    isFavorite = songId in favorites,
                    isCurrent = songId == currentPlayingId,
                    onClick = { onPlaySongs(sortedSongs, index, title) },
                    onToggleFavorite = { FavoritesManager.toggle(songId) },
                    onPlayNext = { onAddNext(song) },
                    onAddToEnd = { onAddToEnd(song) },
                ) {
                    onDelete(song)
                }

            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
private fun detailSongKey(index: Int, song: Song): Long = song.id
