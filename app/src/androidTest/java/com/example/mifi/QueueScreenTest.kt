package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test

class QueueScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun resetTheme() {
        ThemeManager.setMode(ThemeMode.SYSTEM)
    }

    @Test
    fun queueScreen_displaysQueueHeaderAndNowPlaying() {
        val mockMediaItem = TestDataFactory.createMockMediaItem(
            title = "Current Song",
            artist = "Current Artist",
        )
        val mockQueue = TestDataFactory.createMockQueue(count = 2)

        composeTestRule.setContent {
            MiFiTheme {
                QueueScreenContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    queue = mockQueue,
                    dominantColor = Color.Blue,
                    onDismiss = {},
                    onItemClick = {},
                ) {}
            }
        }

        composeTestRule.onNodeWithText("Cola de reproducción").assertIsDisplayed()
        composeTestRule.onNodeWithText("Current Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("Current Artist").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reproduciendo ahora").assertIsDisplayed()
        composeTestRule.onNodeWithText("A continuación · 2", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Song #1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Song #2").assertIsDisplayed()
    }

    @Test
    fun queueScreen_emptyQueue_showsEmptyMessage() {
        val mockMediaItem = TestDataFactory.createMockMediaItem()

        composeTestRule.setContent {
            MiFiTheme {
                QueueScreenContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    queue = emptyList(),
                    dominantColor = Color.Blue,
                    onDismiss = {},
                    onItemClick = {},
                ) {}
            }
        }

        composeTestRule.onNodeWithText("No hay más canciones en la cola.").assertIsDisplayed()
    }

    @Test
    fun queueScreen_clickItem_triggersOnItemClick() {
        var clickedIndex: Int? = null
        val mockQueue = TestDataFactory.createMockQueue(count = 2)

        composeTestRule.setContent {
            MiFiTheme {
                QueueScreenContent(
                    mediaItem = TestDataFactory.createMockMediaItem(),
                    art = null,
                    queue = mockQueue,
                    dominantColor = Color.Blue,
                    onDismiss = {},
                    onItemClick = { index -> clickedIndex = index },
                ) {}
            }
        }

        composeTestRule.onNodeWithText("Song #1").performClick()
        assertEquals(0, clickedIndex)
    }

    @Test
    fun queueScreen_clickDismiss_triggersOnDismiss() {
        var dismissed = false

        composeTestRule.setContent {
            MiFiTheme {
                QueueScreenContent(
                    mediaItem = TestDataFactory.createMockMediaItem(),
                    art = null,
                    queue = emptyList(),
                    dominantColor = Color.Blue,
                    onDismiss = { dismissed = true },
                    onItemClick = {},
                ) {}
            }
        }

        composeTestRule.onNodeWithContentDescription("Cerrar").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun tidalQueueScreen_displaysTidalQueueHeaderAndContent() {
        ThemeManager.setMode(ThemeMode.TIDAL)
        val mockMediaItem = TestDataFactory.createMockMediaItem(
            title = "Tidal Current",
            artist = "Tidal Artist",
        )
        val mockQueue = TestDataFactory.createMockQueue(count = 1)

        composeTestRule.setContent {
            MiFiTheme(darkTheme = true) {
                QueueScreenContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    queue = mockQueue,
                    dominantColor = Color.White,
                    onDismiss = {},
                    onItemClick = {},
                ) {}
            }
        }

        composeTestRule.onNodeWithText("Cola de reproducción").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tidal Current").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tidal Artist").assertIsDisplayed()
        composeTestRule.onNodeWithText("A continuación · 1", substring = true).assertIsDisplayed()

        ThemeManager.setMode(ThemeMode.SYSTEM)
    }

    @Test
    fun queueScreen_adaptsToDarkAndLightThemeSelections() {
        val mockMediaItem = TestDataFactory.createMockMediaItem(
            title = "Themed Song",
            artist = "Themed Artist",
        )

        ThemeManager.setMode(ThemeMode.DARK)
        composeTestRule.setContent {
            MiFiTheme(darkTheme = true) {
                QueueScreenContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    queue = TestDataFactory.createMockQueue(count = 1),
                    dominantColor = Color.White,
                    onDismiss = {},
                    onItemClick = {},
                ) {}
            }
        }
        composeTestRule.onNodeWithText("Themed Song").assertIsDisplayed()

        ThemeManager.setMode(ThemeMode.LIGHT)
        composeTestRule.setContent {
            MiFiTheme(darkTheme = false) {
                QueueScreenContent(
                    mediaItem = mockMediaItem,
                    art = null,
                    queue = TestDataFactory.createMockQueue(count = 1),
                    dominantColor = Color.Blue,
                    onDismiss = {},
                    onItemClick = {},
                ) {}
            }
        }
        composeTestRule.onNodeWithText("Themed Artist").assertIsDisplayed()
    }
}
