package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class QueueScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
                    onRemoveItem = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Cola de reproducción").assertIsDisplayed()
        composeTestRule.onNodeWithText("Current Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("Current Artist").assertIsDisplayed()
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
                    onRemoveItem = {},
                )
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
                    onRemoveItem = {},
                )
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
                    onRemoveItem = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Cerrar").performClick()
        assertTrue(dismissed)
    }
}
