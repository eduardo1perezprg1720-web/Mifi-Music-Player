package com.example.mifi

import android.content.ContentUris
import android.provider.MediaStore
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.example.mifi.ui.theme.MiFiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AlbumArtThumbnail(
    songId: Long,
    size: Dp,
    modifier: Modifier = Modifier,
    pixels: Int = 256,
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    var bitmap by remember(songId) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(songId) {
        if (!isInspection) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        songId,
                    )
                    context.contentResolver.loadThumbnail(uri, Size(pixels, pixels), null)
                        .asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        bitmap?.let {
            Image(
                it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AlbumArtThumbnailPreview() {
    MiFiTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            AlbumArtThumbnail(songId = 1L, size = 120.dp)
        }
    }
}

@Composable
fun rememberSongThumbnail(songId: Long?, pixels: Int = 256): ImageBitmap? {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    var bitmap by remember(songId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(songId) {
        bitmap = if ((songId == null) || isInspection) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        songId,
                    )
                    context.contentResolver.loadThumbnail(uri, Size(pixels, pixels), null)
                        .asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return bitmap
}

@Composable
fun rememberDominantColor(art: ImageBitmap?): Color {
    var dominantColor by remember(art) { mutableStateOf(Color(0xFF2C3A50)) }

    LaunchedEffect(art) {
        if (art != null) {
            withContext(Dispatchers.IO) {
                    try {
                    val androidBitmap = art.asAndroidBitmap()
                    val palette = Palette.from(androidBitmap).generate()
                    val vibrant = palette.getVibrantColor(0.toInt())
                    val dominantInt = if (vibrant != 0) vibrant else palette.getDominantColor(0xFF2C3A50.toInt())
                    dominantColor = Color(dominantInt)
                    } catch (_: Exception) {
                        // Keep the default neutral color if palette extraction fails.
                    }
            }
        }
    }
    return dominantColor
}

@Composable
fun rememberAlbumArtBackground(dominantColor: Color): Color {
    return remember(dominantColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(dominantColor.toArgb(), hsv)
        hsv[1] = (hsv[1] * 0.85f).coerceIn(0.35f, 0.82f)
        hsv[2] = (hsv[2] * 0.58f).coerceIn(0.32f, 0.55f)
        Color(android.graphics.Color.HSVToColor(hsv))
    }
}
