package com.example.mifi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.mifi.ui.theme.MiFiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            LaunchedEffect(Unit) {
                ThemeManager.init(context)
            }
            val themeMode by ThemeManager.mode.collectAsState()
            val albumArtScheme by AlbumArtThemeManager.scheme.collectAsState()
            val useDarkTheme = when (themeMode) {
                ThemeMode.DARK, ThemeMode.TIDAL -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM, ThemeMode.DYNAMIC, ThemeMode.ALBUM_ART -> isSystemInDarkTheme()
            }
            val useDynamicColor = themeMode == ThemeMode.DYNAMIC
            val isTidal = themeMode == ThemeMode.TIDAL
            val activeAlbumArtScheme = if (themeMode == ThemeMode.ALBUM_ART) albumArtScheme else null

            MiFiTheme(
                darkTheme = useDarkTheme,
                dynamicColor = useDynamicColor,
                tidalTheme = isTidal,
                albumArtColorScheme = activeAlbumArtScheme,
            ) {
                LibraryScreen()
            }
        }
    }
}
