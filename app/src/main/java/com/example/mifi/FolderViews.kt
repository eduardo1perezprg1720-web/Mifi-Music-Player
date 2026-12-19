package com.example.mifi

import android.content.ContentUris
import android.provider.MediaStore
import android.util.Size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FolderArtThumbnail(
    songs: List<Song>,
    size: Dp,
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
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id,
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
        contentAlignment = Alignment.Center,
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
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
fun FolderList(
    folders: List<FolderInfo>,
    onClick: (FolderInfo) -> Unit,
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
                },
            )
        }
    }
}
