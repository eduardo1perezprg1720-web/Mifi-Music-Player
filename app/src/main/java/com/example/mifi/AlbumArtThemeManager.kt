package com.example.mifi

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

object AlbumArtThemeManager {
    val scheme = MutableStateFlow<ColorScheme?>(null)

    suspend fun updateFromArt(art: ImageBitmap?, isDarkTheme: Boolean) {
        if (art == null) {
            scheme.value = null
            return
        }
        withContext(Dispatchers.IO) {
            runCatching {
                val androidBitmap = art.asAndroidBitmap()
                val palette = Palette.from(androidBitmap).generate()
                val dominantInt = palette.getDominantColor(0xFFD4AF37.toInt())
                val vibrantInt = palette.getVibrantColor(dominantInt)
                val darkMutedInt = palette.getDarkMutedColor(dominantInt)
                val lightMutedInt = palette.getLightMutedColor(dominantInt)

                val primary = Color(vibrantInt)
                val bgInt = if (isDarkTheme) darkMutedInt else lightMutedInt
                val background = Color(bgInt)

                val bgLuminance = background.luminance()
                val onBackground = if (bgLuminance < 0.5f) Color(0xFFFFFFFF) else Color(0xFF0F172A)
                val onSurfaceVariant = if (bgLuminance < 0.5f) Color(0xFFCBD5E1) else Color(0xFF475569)

                val primaryLuminance = primary.luminance()
                val onPrimary = if (primaryLuminance < 0.5f) Color(0xFFFFFFFF) else Color(0xFF0F172A)

                val surfaceVariant = lerp(background, primary, 0.18f)
                val surfaceContainerVal = lerp(background, primary, 0.12f)
                val surfaceContainerHighVal = lerp(background, primary, 0.22f)
                val surfaceContainerHighestVal = lerp(background, primary, 0.30f)
                val outline = lerp(background, primary, 0.4f)
                val primaryContainer = lerp(background, primary, 0.35f)

                val containerLuminance = primaryContainer.luminance()
                val onPrimaryContainer = if (containerLuminance < 0.5f) Color(0xFFFFFFFF) else Color(0xFF0F172A)

                val newScheme = if (isDarkTheme) {
                    darkColorScheme(
                        primary = primary,
                        onPrimary = onPrimary,
                        primaryContainer = primaryContainer,
                        onPrimaryContainer = onPrimaryContainer,
                        secondary = surfaceVariant,
                        onSecondary = onBackground,
                        background = background,
                        onBackground = onBackground,
                        surface = background,
                        onSurface = onBackground,
                        surfaceVariant = surfaceVariant,
                        onSurfaceVariant = onSurfaceVariant,
                        surfaceContainerLowest = background,
                        surfaceContainerLow = surfaceContainerVal,
                        surfaceContainer = surfaceContainerVal,
                        surfaceContainerHigh = surfaceContainerHighVal,
                        surfaceContainerHighest = surfaceContainerHighestVal,
                        outline = outline,
                    )
                } else {
                    lightColorScheme(
                        primary = primary,
                        onPrimary = onPrimary,
                        primaryContainer = primaryContainer,
                        onPrimaryContainer = onPrimaryContainer,
                        secondary = surfaceVariant,
                        onSecondary = onBackground,
                        background = background,
                        onBackground = onBackground,
                        surface = background,
                        onSurface = onBackground,
                        surfaceVariant = surfaceVariant,
                        onSurfaceVariant = onSurfaceVariant,
                        surfaceContainerLowest = background,
                        surfaceContainerLow = surfaceContainerVal,
                        surfaceContainer = surfaceContainerVal,
                        surfaceContainerHigh = surfaceContainerHighVal,
                        surfaceContainerHighest = surfaceContainerHighestVal,
                        outline = outline,
                    )
                }
                scheme.value = newScheme
            }
        }
    }
}