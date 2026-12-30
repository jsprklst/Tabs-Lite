package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.Preference
import com.gbros.tabslite.data.Settings
import org.junit.Assert.*
import org.junit.Test

class AdaptiveAutoscrollTest {
    private val slider = 0.5f
    private val rate = timedScrollRate(slider)

    private fun sample(durationMs: Long = 20_000L): AdaptiveAutoscrollLearner =
        AdaptiveAutoscrollLearner(slider, 800f).apply {
            recordAutomatic(1f, 0)
            recordAutomatic(rate * durationMs / 1000f - 1f, durationMs)
        }

    @Test fun forwardAndBackwardCorrectionsAdjustRateGradually() {
        val faster = sample().correction(100f, 20_000L)!!
        val slower = sample().correction(-100f, 20_000L)!!
        assertEquals(rate * 1.1f, timedScrollRate(faster), 0.001f)
        assertEquals(rate * 0.9f, timedScrollRate(slower), 0.001f)
        assertTrue(faster > slider)
        assertTrue(slower < slider)
    }

    @Test fun smallCorrectionUsesHalfOfTheObservedSpeedError() {
        val next = sample().correction(20f, 20_000L)!!
        assertEquals(rate + 0.5f, timedScrollRate(next), 0.001f)
    }

    @Test fun largeJumpsAndTinyTouchesDoNotChangeSpeed() {
        assertNull(sample().correction(250f, 20_000L))
        assertNull(sample().correction(-250f, 20_000L))
        assertNull(sample().correction(2f, 20_000L))
        assertNull(AdaptiveAutoscrollLearner(slider, 800f).correction(50f, 20_000L))
    }

    @Test fun correctionsAccumulateUntilEnoughTimeHasElapsed() {
        val learner = sample(5_000)
        assertNull(learner.correction(12f, 5_000L))
        learner.recordAutomatic(rate * 5, 10_000L)
        val next = learner.correction(12f, 10_000L)!!
        assertEquals(rate + 1.2f, timedScrollRate(next), 0.001f)
    }

    @Test fun speedCurveCanBeInvertedAcrossSliderRange() {
        for (value in listOf(0.1f, 0.25f, 0.5f, 0.75f, 0.95f)) {
            assertEquals(value, sliderForScrollRate(timedScrollRate(value)), 0.0001f)
        }
    }

    @Test fun adaptiveLearningIsEnabledByDefaultAndCanBeDisabled() {
        assertTrue(Settings.fromPreferences(emptyMap()).adaptiveAutoscroll)
        assertFalse(Settings.fromPreferences(mapOf(Preference.ADAPTIVE_AUTOSCROLL to "false")).adaptiveAutoscroll)
    }
}
