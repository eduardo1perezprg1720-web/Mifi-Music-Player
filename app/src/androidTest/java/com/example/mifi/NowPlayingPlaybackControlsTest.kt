package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.Player
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NowPlayingPlaybackControlsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun portraitControlsForwardModeTransportAndLyricsActions() {
        var playbackModeTapCount = 0
        var previousCount = 0
        var playPauseCount = 0
        var nextCount = 0
        var lyricsCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingPlaybackControls(
                    isLandscape = false,
                    isPlaying = false,
                    isShuffleActive = false,
                    repeatMode = Player.REPEAT_MODE_OFF,
                    dominantColor = Color.Blue,
                    onCyclePlaybackMode = { playbackModeTapCount++ },
                    onPrevious = { previousCount++ },
                    onPlayPause = { playPauseCount++ },
                    onNext = { nextCount++ },
                    onAddToPlaylist = {},
                    onToggleLyrics = { lyricsCount++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Sin repetir").performClick()
        assertTrue(
            composeTestRule.onAllNodesWithText("Aleatorio").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithContentDescription("Canción anterior").performClick()
        composeTestRule.onNodeWithContentDescription("Reproducir").performClick()
        composeTestRule.onNodeWithContentDescription("Siguiente canción").performClick()
        composeTestRule.onNodeWithContentDescription("Mostrar letra").performClick()

        assertEquals(1, playbackModeTapCount)
        assertEquals(1, previousCount)
        assertEquals(1, playPauseCount)
        assertEquals(1, nextCount)
        assertEquals(1, lyricsCount)
    }

    @Test
    fun playbackModeButtonReflectsShuffleAndCyclesOnTap() {
        var playbackModeTapCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingPlaybackControls(
                    isLandscape = false,
                    isPlaying = true,
                    isShuffleActive = true,
                    repeatMode = Player.REPEAT_MODE_OFF,
                    dominantColor = Color.Blue,
                    onCyclePlaybackMode = { playbackModeTapCount++ },
                    onPrevious = {},
                    onPlayPause = {},
                    onNext = {},
                    onAddToPlaylist = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Modo aleatorio").performClick()
        composeTestRule.onNodeWithContentDescription("Mostrar letra").assertIsDisplayed()

        assertEquals(1, playbackModeTapCount)
    }

    @Test
    fun playbackModeCyclesThroughShuffleAndRepeatStates() {
        var state = PlaybackModeState(false, Player.REPEAT_MODE_OFF)

        state = nextPlaybackMode(state)
        assertEquals(PlaybackModeState(true, Player.REPEAT_MODE_OFF), state)
        state = nextPlaybackMode(state)
        assertEquals(PlaybackModeState(false, Player.REPEAT_MODE_ALL), state)
        state = nextPlaybackMode(state)
        assertEquals(PlaybackModeState(false, Player.REPEAT_MODE_ONE), state)
        state = nextPlaybackMode(state)
        assertEquals(PlaybackModeState(false, Player.REPEAT_MODE_OFF), state)
    }

    @Test
    fun landscapeControlsOmitQueueButton() {
        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingPlaybackControls(
                    isLandscape = true,
                    isPlaying = false,
                    isShuffleActive = false,
                    repeatMode = Player.REPEAT_MODE_OFF,
                    dominantColor = Color.Blue,
                    onCyclePlaybackMode = {},
                    onPrevious = {},
                    onPlayPause = {},
                    onNext = {},
                    onAddToPlaylist = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Añadir a playlist").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithContentDescription("Cola").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun portraitUtilityActionsForwardQueueFavoriteAndPlaylistActions() {
        var queueCount = 0
        var favoriteCount = 0
        var playlistCount = 0

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingUtilityActions(
                    isFavorite = false,
                    dominantColor = Color.Blue,
                    onShowQueue = { queueCount++ },
                    onToggleFavorite = { favoriteCount++ },
                    onAddToPlaylist = { playlistCount++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Cola").performClick()
        composeTestRule.onNodeWithContentDescription("Añadir a favoritos").performClick()
        composeTestRule.onNodeWithContentDescription("Añadir a playlist").performClick()

        assertEquals(1, queueCount)
        assertEquals(1, favoriteCount)
        assertEquals(1, playlistCount)
    }
}
