package com.example.mifi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EqualizerDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun equalizerScreen_displaysTitleAndOptions() {
        composeTestRule.setContent {
            MiFiTheme {
                EqualizerScreen(onBack = {})
            }
        }

        composeTestRule.onNodeWithText("Ecualizador").assertIsDisplayed()
        composeTestRule.onNodeWithText("ReplayGain").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ecualizador de audio").assertIsDisplayed()
        composeTestRule.onNodeWithText("Restablecer").assertIsDisplayed()
    }

    @Test
    fun equalizerScreen_clickBack_triggersOnBack() {
        var backTriggered = false

        composeTestRule.setContent {
            MiFiTheme {
                EqualizerScreen(onBack = { backTriggered = true })
            }
        }

        composeTestRule.onNodeWithContentDescription("Volver").performClick()
        assertTrue(backTriggered)
    }
}
