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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ArtistAvatar(
    artistName: String,
    representativeSongId: Long,
    size: Dp,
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
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        AlbumArtThumbnail(songId = representativeSongId, size = size, pixels = 128)
    }
}

@Composable
fun ArtistList(
    artists: List<ArtistInfo>,
    onClick: (ArtistInfo) -> Unit,
    onPickImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomBarPad = LocalBottomBarContentPadding.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 4.dp,
            top = 4.dp,
            end = 4.dp,
            bottom = 4.dp + bottomBarPad,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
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
                        size = 48.dp,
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
                            border = liquidGlassBorder(),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Cambiar foto del artista") },
                                onClick = {
                                    menuExpanded = false
                                    onPickImage(artist.name)
                                },
                            )
                            if (hasCustomImage) {
                                DropdownMenuItem(
                                    text = { Text("Restaurar foto predeterminada") },
                                    onClick = {
                                        menuExpanded = false
                                        ArtistImageManager.removeCustomImage(artist.name)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}
