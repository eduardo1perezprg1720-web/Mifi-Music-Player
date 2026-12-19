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

class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun settingsScreen_displaysMainOptions() {
        composeTestRule.setContent {
            MiFiTheme {
                SettingsScreen(onClose = {})
            }
        }

        composeTestRule.onNodeWithText("Ajustes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tema").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ecualizador").assertIsDisplayed()
        composeTestRule.onNodeWithText("Temporizador de apagado").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_clickBack_triggersOnClose() {
        var closed = false

        composeTestRule.setContent {
            MiFiTheme {
                SettingsScreen(onClose = { closed = true })
            }
        }

        composeTestRule.onNodeWithContentDescription("Volver").performClick()
        assertTrue(closed)
    }

    @Test
    fun settingsScreen_navigateToThemeOption() {
        composeTestRule.setContent {
            MiFiTheme {
                SettingsScreen(onClose = {})
            }
        }

        composeTestRule.onNodeWithText("Tema").performClick()
        composeTestRule.onNodeWithText("Personaliza la apariencia visual de la aplicación").assertDoesNotExist()
    }
}
