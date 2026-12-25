package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NowPlayingTopBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun topBarForwardsCloseAndEqualizerActionsFromMoreMenu() {
        var closeCount = 0
        var equalizerCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    onClose = { closeCount++ },
                    onOpenEqualizer = { equalizerCount++ },
                    onOpenSleepTimer = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Cerrar reproductor").performClick()
        assertTrue(
            composeTestRule.onAllNodesWithContentDescription("Ecualizador")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        composeTestRule.onNodeWithContentDescription("Más opciones").performClick()
        composeTestRule.onNodeWithText("Ecualizador").performClick()

        assertEquals(1, closeCount)
        assertEquals(1, equalizerCount)
    }

    @Test
    fun volumeActionOpensSystemVolumeSlider() {
        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    onClose = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Ajustar volumen").performClick()
        composeTestRule.onNodeWithContentDescription("Volumen del dispositivo").assertIsDisplayed()
    }

    @Test
    fun moreOptionsOpenSleepTimer() {
        var sleepTimerCount = 0
        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    onClose = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = { sleepTimerCount++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Más opciones").performClick()
        composeTestRule.onNodeWithText("Temporizador").performClick()

        assertEquals(1, sleepTimerCount)
    }

    @Test
    fun moreOptionsExposeAndForwardTrackActions() {
        var editCount = 0
        var deleteCount = 0
        var shareCount = 0
        var detailsCount = 0
        var albumCount = 0
        var artistCount = 0
        var setAsCount = 0
        var settingsCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingTopBar(
                    dominantColor = Color.Blue,
                    onClose = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onEditTrack = { editCount++ },
                    onDeleteTrack = { deleteCount++ },
                    onShareTrack = { shareCount++ },
                    onShowTrackDetails = { detailsCount++ },
                    onShowAlbum = { albumCount++ },
                    onShowArtist = { artistCount++ },
                    onSetAs = { setAsCount++ },
                ) { settingsCount++ }
            }
        }

        fun clickMenuItem(label: String) {
            composeTestRule.onNodeWithContentDescription("Más opciones").performClick()
            composeTestRule.onNodeWithText(label).performScrollTo().performClick()
        }

        clickMenuItem("Editar información")
        clickMenuItem("Eliminar de mi teléfono")
        clickMenuItem("Compartir")
        clickMenuItem("Detalles de la pista")
        clickMenuItem("Álbum")
        clickMenuItem("Artista")
        clickMenuItem("Definir como")
        clickMenuItem("Ajustes")

        assertEquals(1, editCount)
        assertEquals(1, deleteCount)
        assertEquals(1, shareCount)
        assertEquals(1, detailsCount)
        assertEquals(1, albumCount)
        assertEquals(1, artistCount)
        assertEquals(1, setAsCount)
        assertEquals(1, settingsCount)
    }
}
