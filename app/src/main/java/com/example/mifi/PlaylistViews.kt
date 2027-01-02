package com.example.mifi

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AddToPlaylistDialog(songId: Long, onDismiss: () -> Unit) {
    val playlists by PlaylistManager.playlists.collectAsState()
    var showCreate by remember { mutableStateOf(value = false) }

    if (showCreate) {
        CreatePlaylistDialog(onDismiss = { showCreate = false }) { name ->
            PlaylistManager.create(name)
            PlaylistManager.addSong(name, songId)
            showCreate = false
            onDismiss()
        }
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
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("+ Nueva lista") }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider()
                }
                playlists.forEach { (name) ->
                    TextButton(
                        onClick = { PlaylistManager.addSong(name, songId); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(name) }
                }
            }
        },
    )
}

@Composable
fun PlaylistSection(
    onOpenPlaylist: (Playlist) -> Unit,
    onPickPlaylistCover: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCreatePlaylist: () -> Unit = {},
    playlists: List<Playlist> = PlaylistManager.playlists.collectAsState().value,
) {
    var playlistToRename by remember { mutableStateOf<String?>(null) }
    val customImages by PlaylistImageManager.customImages.collectAsState()

    if (playlistToRename != null) {
        RenamePlaylistDialog(
            oldName = playlistToRename!!,
            onDismiss = { playlistToRename = null },
        ) { newName ->
            PlaylistManager.rename(playlistToRename!!, newName)
            playlistToRename = null
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Playlists",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = onCreatePlaylist) {
                Icon(
                    PlayerIcons.Add,
                    contentDescription = "Nueva playlist",
                )
            }
        }

        if (playlists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Aún no tienes listas de reproducción.\nToca el botón '+' abajo para crear una.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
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
                    bottom = 4.dp + bottomBarPad,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(playlists, key = Playlist::name) { (name, songIds) ->
                    var menuExpanded by remember { mutableStateOf(value = false) }
                    val firstSongId = songIds.firstOrNull()
                    val customCoverPath = customImages[name]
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
                            .clickable { onOpenPlaylist(Playlist(name, songIds)) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            if (coverBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Image(
                                        bitmap = coverBitmap!!,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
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
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        PlayerIcons.Queue,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        content = { Text(name, maxLines = 1) },
                        supportingContent = { Text("${songIds.size} canciones") },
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
                                    border = liquidGlassBorder(),
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Cambiar nombre") },
                                        onClick = {
                                            menuExpanded = false
                                            playlistToRename = name
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cambiar carátula") },
                                        onClick = {
                                            menuExpanded = false
                                            onPickPlaylistCover(name)
                                        },
                                    )
                                    if (customCoverPath != null) {
                                        DropdownMenuItem(
                                            text = { Text("Restaurar carátula predeterminada") },
                                            onClick = {
                                                menuExpanded = false
                                                PlaylistImageManager.removeCustomImage(name)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Eliminar") },
                                        onClick = {
                                            menuExpanded = false
                                            PlaylistManager.delete(name)
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre de la lista") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
fun RenamePlaylistDialog(oldName: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(oldName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar lista") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre de la lista") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name) }, enabled = name.isNotBlank() && (name != oldName)) { Text("Renombrar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
