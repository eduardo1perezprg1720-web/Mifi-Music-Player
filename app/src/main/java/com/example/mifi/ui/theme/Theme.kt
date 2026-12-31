package com.example.mifi.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = GoldOnPale,
    primaryContainer = GoldDeep,
    onPrimaryContainer = GoldOnDeep,
    secondary = CreamMuted,
    onSecondary = NearBlack,
    background = NearBlack,
    onBackground = Cream,
    surface = NearBlack,
    onSurface = Cream,
    surfaceVariant = NearBlack,
    onSurfaceVariant = CreamMuted,
    surfaceDim = NearBlack,
    surfaceBright = NearBlack,
    surfaceContainerLowest = NearBlack,
    surfaceContainerLow = NearBlack,
    surfaceContainer = NearBlack,
    surfaceContainerHigh = NearBlack,
    surfaceContainerHighest = NearBlack,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

private val LightColorScheme = lightColorScheme(
    primary = GoldDark,
    onPrimary = Color.White,
    primaryContainer = GoldPale,
    onPrimaryContainer = GoldOnPale,
    secondary = WarmGray,
    onSecondary = Color.White,
    background = Ivory,
    onBackground = InkBrown,
    surface = Ivory,
    onSurface = InkBrown,
    surfaceVariant = IvoryVariant,
    onSurfaceVariant = InkBrownMuted,
    surfaceDim = SurfaceDimLight,
    surfaceBright = SurfaceBrightLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val TidalColorScheme = darkColorScheme(
    primary = Color(0xFF00FFFF), // Tidal Cyan
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF003344),
    onPrimaryContainer = Color(0xFF00FFFF),
    secondary = Color(0xFFB3B3B3),
    onSecondary = Color.Black,
    background = Color(0xFF000000), // Pure Black (Tidal style)
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = Color(0xFFB3B3B3),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF1A1A1A),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF222222),
    outline = Color(0xFF262626),
    outlineVariant = Color(0xFF1A1A1A),
)

@Composable
fun MiFiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    tidalTheme: Boolean = false,
    albumArtColorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        albumArtColorScheme != null -> albumArtColorScheme
        tidalTheme -> TidalColorScheme
        dynamicColor && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val isLightBg = colorScheme.background.luminance() > 0.5f
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = isLightBg
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
