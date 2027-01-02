package com.example.mifi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NowPlayingBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun nowPlayingBar_showsFourPrimaryTabsAndForwardsLibrarySelection() {
        var selectedTab = LibraryTab.CANCIONES

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingBarContent(
                    mediaItem = null,
                    art = null,
                    isPlaying = false,
                    onOpen = {},
                    onSeekToPrevious = {},
                    onPlayPause = {},
                    onSeekToNext = {},
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Canciones").assertIsDisplayed()
        composeTestRule.onNodeWithText("Álbum").assertIsDisplayed()
        composeTestRule.onNodeWithText("Favoritos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Biblioteca").performClick()

        assertEquals(LibraryTab.BIBLIOTECA, selectedTab)
    }

    @Test
    fun nowPlayingBar_displaysMediaItemTitleAndArtist() {
        val mockMediaItem = TestDataFactory.createMockMediaItem(
            title = "Bohemian Rhapsody",
            artist = "Queen",
        )

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingBarContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    isPlaying = false,
                    positionMs = 30000L,
                    onOpen = {},
                    onSeekToPrevious = {},
                    onPlayPause = {},
                    onSeekToNext = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Bohemian Rhapsody").assertIsDisplayed()
        composeTestRule.onNodeWithText("Queen · 00:30", substring = true).assertIsDisplayed()
    }

    @Test
    fun nowPlayingBar_playPauseClick_triggersCallback() {
        var playPauseCalled = false
        val mockMediaItem = TestDataFactory.createMockMediaItem()

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingBarContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    isPlaying = false,
                    onOpen = {},
                    onSeekToPrevious = {},
                    onPlayPause = { playPauseCalled = true },
                    onSeekToNext = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Reproducir").performClick()
        assertTrue(playPauseCalled)
    }

    @Test
    fun nowPlayingBar_whenPlaying_displaysPauseButton() {
        var playPauseCalled = false
        val mockMediaItem = TestDataFactory.createMockMediaItem()

        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingBarContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    isPlaying = true,
                    onOpen = {},
                    onSeekToPrevious = {},
                    onPlayPause = { playPauseCalled = true },
                    onSeekToNext = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Pausa").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pausa").performClick()
        assertTrue(playPauseCalled)
    }

    @Test
    fun nowPlayingBar_whenNoMediaItem_hidesPlayerPill() {
        composeTestRule.setContent {
            MiFiTheme {
                NowPlayingBarContent(
                    mediaItem = null,
                    art = null,
                    isPlaying = false,
                    onOpen = {},
                    onSeekToPrevious = {},
                    onPlayPause = {},
                    onSeekToNext = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Reproducir").assertDoesNotExist()
        composeTestRule.onNodeWithText("Canciones").assertIsDisplayed()
        composeTestRule.onNodeWithText("Biblioteca").assertIsDisplayed()
    }
}
