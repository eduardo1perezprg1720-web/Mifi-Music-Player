package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NowPlayingTopBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun topBarForwardsCloseAction() {
        var closeCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    playbackOrigin = "Música",
                    artist = "Artista",
                    onClose = { closeCount++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Cerrar reproductor").performClick()
        assertEquals(1, closeCount)
    }

    @Test
    fun volumeActionOpensSystemVolumeSlider() {
        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    playbackOrigin = "Música",
                    artist = "Artista",
                    onClose = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Ajustar volumen").performClick()
        composeTestRule.onNodeWithContentDescription("Volumen del dispositivo").assertIsDisplayed()
    }
}
