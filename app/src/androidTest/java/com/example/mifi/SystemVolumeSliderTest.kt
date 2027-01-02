package com.example.mifi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.example.mifi.ui.theme.MiFiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SystemVolumeSliderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun sliderShowsCurrentLevelAndReportsUserChanges() {
        var requestedVolume = -1f

        composeTestRule.setContent {
            MiFiTheme {
                SystemVolumeSlider(
                    value = 0.55f,
                    enabled = true,
                    dominantColor = Color.Blue,
                    onValueChange = { requestedVolume = it },
                    onValueChangeFinished = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Volumen").assertIsDisplayed()
        composeTestRule.onNodeWithText("55%").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Volumen del dispositivo")
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                setProgress(0.8f).let { }
            }

        assertEquals(0.8f, requestedVolume, 0.01f)
    }
}
