package com.gbros.tabslite.ui.tab

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The size of [AutoscrollFloatingActionButton] */
@RunWith(RobolectricTestRunner::class)
class AutoscrollButtonTest {
    /** Shows the button */
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w780dp-h360dp-land")
    fun thePauseButtonKeepsItsSizeOnAPhoneInLandscape() {
        compose.setContent {
            AppTheme {
                AutoscrollFloatingActionButton(
                    sliderValue = 0.5f, paused = false, onValueChange = {}, onValueChangeFinished = {}, onButtonClick = {}, canFollowChords = true,
                )
            }
        }

        val bounds = compose.onNode(hasClickAction() and hasAnyDescendant(hasContentDescription("Pause")), useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertEquals(56.dp, bounds.bottom - bounds.top)
    }
    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun adaptiveChordsCanBeToggledUnderTheSpeedSliderAndWhilePaused() {
        val enabled = mutableStateOf(false)
        val paused = mutableStateOf(false)
        var speedChanges = 0
        var playClicks = 0
        compose.setContent {
            AppTheme {
                AutoscrollFloatingActionButton(
                    sliderValue = 0.5f, paused = paused.value,
                    onValueChange = { speedChanges++ }, onValueChangeFinished = {},
                    onButtonClick = { playClicks++ },
                    adaptiveChords = enabled.value,
                    onAdaptiveChordsChanged = { enabled.value = it },
                )
            }
        }
        val adaptive = compose.onNodeWithContentDescription("Adaptive chords")
        compose.onNodeWithContentDescription("Autoscroll speed").assertIsDisplayed()
        val sliderSlot = compose.onNodeWithTag("autoscrollSpeedArea", useUnmergedTree = true)
        adaptive.assertIsOff()
        org.junit.Assert.assertTrue(adaptive.getUnclippedBoundsInRoot().top >= sliderSlot.getUnclippedBoundsInRoot().bottom)
        adaptive.performClick().assertIsOn()
        compose.runOnIdle { paused.value = true }
        adaptive.assertIsDisplayed()
        adaptive.performClick().assertIsOff()
        compose.runOnIdle {
            assertEquals(0, speedChanges)
            assertEquals(0, playClicks)
        }
    }

    @Test fun adaptiveChordsAreOmittedWithoutAHandler() {
        compose.setContent {
            AppTheme {
                AutoscrollFloatingActionButton(
                    sliderValue = 0.5f, paused = true, onValueChange = {},
                    onValueChangeFinished = {}, onButtonClick = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Adaptive chords").assertDoesNotExist()
    }

}
