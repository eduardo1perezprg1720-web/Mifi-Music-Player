package com.example.mifi

import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NowPlayingTrackActionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun trackDetailsShowSongMetadata() {
        val song = testSong()

        composeTestRule.setContent {
            MiFiTheme {
                TrackDetailsDialog(song = song, onDismiss = {})
            }
        }

        composeTestRule.onNodeWithText("Detalles de la pista").assertIsDisplayed()
        composeTestRule.onNodeWithText("Título de prueba").assertIsDisplayed()
        composeTestRule.onNodeWithText("Artista de prueba").assertIsDisplayed()
        composeTestRule.onNodeWithText("Álbum de prueba").assertIsDisplayed()
    }

    @Test
    fun setAsDialogReturnsSelectedSystemSoundType() {
        var selectedType: Int? = null

        composeTestRule.setContent {
            MiFiTheme {
                SetAsDialog(
                    onDismiss = {},
                    onSetAs = { selectedType = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Alarma").performClick()

        assertEquals(RingtoneManager.TYPE_ALARM, selectedType)
    }

    private fun testSong() = Song(
        id = 1L,
        title = "Título de prueba",
        artist = "Artista de prueba",
        album = "Álbum de prueba",
        durationMs = 120_000L,
        mimeType = "audio/mpeg",
        uri = Uri.parse("content://media/external/audio/media/1"),
        dataPath = "/music/test.mp3",
        trackNumber = 2,
    )
}
