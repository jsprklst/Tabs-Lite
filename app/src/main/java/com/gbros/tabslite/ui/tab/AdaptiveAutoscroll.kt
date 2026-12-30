package com.gbros.tabslite.ui.tab

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.min

/** Timed-scroll speed in dp/s, independent of screen density. */
internal fun timedScrollRate(slider: Float): Float =
    autoscrollDelayMs(slider)?.let { 1000f / (it * AUTOSCROLL_REFERENCE_PX_PER_DP) } ?: 0f

/** The existing slider has a nonlinear speed curve; solve it instead of scaling its position. */
internal fun sliderForScrollRate(rate: Float): Float {
    var low = 0.0001f
    var high = 1f
    repeat(24) {
        val middle = (low + high) / 2f
        if (timedScrollRate(middle) < rate) low = middle else high = middle
    }
    return (low + high) / 2f
}

/** A short measurement window of actual timed movement plus signed, completed touch corrections. */
internal class AdaptiveAutoscrollLearner(
    private val slider: Float,
    viewportHeightDp: Float,
) {
    private val rate = timedScrollRate(slider)
    private val maxCorrection = min(240f, viewportHeightDp * 0.55f)
    private var startMs: Long? = null
    private var automaticDp = 0f
    private var manualDp = 0f

    fun reset(nowMs: Long) {
        startMs = nowMs
        automaticDp = 0f
        manualDp = 0f
    }

    fun recordAutomatic(distanceDp: Float, nowMs: Long) {
        if (distanceDp <= 0f || !distanceDp.isFinite()) return
        val start = startMs
        if (start == null || nowMs - start > 60_000L) reset(nowMs)
        automaticDp += distanceDp
    }

    /** Null means an insufficient or nonrepresentative sample; never learn from a large jump. */
    fun correction(distanceDp: Float, nowMs: Long): Float? {
        val start = startMs ?: return null
        val elapsed = nowMs - start
        if (!distanceDp.isFinite() || abs(distanceDp) > maxCorrection || elapsed > 60_000L) {
            reset(nowMs)
            return null
        }
        if (abs(distanceDp) < 6f || rate <= 0f) return null
        manualDp += distanceDp
        if (elapsed < 8_000L || automaticDp < rate * 4f || abs(manualDp) < 6f) return null
        val impliedRate = (automaticDp + manualDp) * 1000f / elapsed
        val error = impliedRate - rate
        // A delayed frame or lengthy drag shouldn't reverse the meaning of the correction.
        if (error * manualDp <= 0f || abs(error) < rate * 0.02f) return null
        val adjusted = (rate + error * 0.5f).coerceIn(rate * 0.9f, rate * 1.1f)
        val next = sliderForScrollRate(adjusted)
        reset(nowMs)
        return next.takeIf { abs(it - slider) > 0.0001f }
    }
}

/** Only the lazy list's consumed touch/fling movement counts; programmatic seeks and timed scrolls don't. */
internal class AdaptiveAutoscrollTracking(
    private val slider: Float,
    viewportHeightDp: Float,
    private val density: Float,
    private val onSpeedChange: (Float, Float) -> Unit,
) : NestedScrollConnection {
    private val learner = AdaptiveAutoscrollLearner(slider, viewportHeightDp)
    private var gestureDp = 0f
    private var followingTouchFling = false
    private var active = true

    fun deactivate() { active = false }

    fun recordAutomatic(px: Float) {
        if (active) learner.recordAutomatic(px / density, SystemClock.elapsedRealtime())
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (active && (source == NestedScrollSource.UserInput || followingTouchFling)) {
            // The content moving up (negative y) is scrolling forward through the song.
            gestureDp -= consumed.y / density
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        followingTouchFling = gestureDp != 0f
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        followingTouchFling = false
        val correction = gestureDp
        gestureDp = 0f
        if (active) learner.correction(correction, SystemClock.elapsedRealtime())?.let { onSpeedChange(slider, it) }
        return Velocity.Zero
    }
}

/** Changing speed explicitly (or changing the song/layout) resets the measurement window. */
@Composable
internal fun rememberAdaptiveAutoscrollTracking(
    enabled: Boolean,
    slider: Float,
    viewportHeightDp: Float,
    layoutKey: List<Any?>,
    onSpeedChange: (Float, Float) -> Unit,
): AdaptiveAutoscrollTracking? {
    val density = LocalDensity.current.density
    val currentOnSpeedChange by rememberUpdatedState(onSpeedChange)
    val tracking = remember(enabled, slider, viewportHeightDp, density, layoutKey) {
        if (enabled) AdaptiveAutoscrollTracking(slider, viewportHeightDp, density) { previous, next ->
            currentOnSpeedChange(previous, next)
        } else null
    }
    DisposableEffect(tracking) { onDispose { tracking?.deactivate() } }
    return tracking
}
