// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.timer.TimerScreen
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CountdownRingTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun waves_goBackToTheTopAsTimePasses() {
        assertEquals(60f, waveShift(4_000), 0.001f)
        assertEquals(45f, waveShift(3_000), 0.001f)
        assertEquals("time is up", 0f, waveShift(0), 0.001f)
    }

    @Test
    fun waves_doNotJumpWhenAMinuteIsAdded() {
        val timer = CountdownTimer.started(now = 0, duration = 90_000)
        val jump = waveShift(timer.addMinute(12_345).leftAt(12_345)) - waveShift(timer.leftAt(12_345))
        for (size in RingSize.entries) assertEquals(size.name, 0f, jump % (360f / size.waves), 0.001f)
    }

    @Test
    fun arc_keepsItsEndsWhileItsWavesMove() {
        // One wave out of four is a quarter of a circle: half of it brings a hollow where there was a top.
        val still = arc(shift = 0f)
        val moved = arc(shift = 45f)

        assertOffset(Offset(0f, -110f), still.getPosition(0f))
        assertOffset(Offset(110f, 0f), still.getPosition(still.length))
        assertOffset(Offset(0f, -90f), moved.getPosition(0f))
        assertOffset(Offset(90f, 0f), moved.getPosition(moved.length))
    }

    @Test
    fun ring_movesWhileTheTimerRunsOnly() {
        // Ten hours: too long for the length of the line to change by itself.
        val running = CountdownTimer.started(System.currentTimeMillis(), duration = 36_000_000)
        var timer by mutableStateOf(running)
        rule.mainClock.autoAdvance = false
        rule.setContent { M3ClockTheme { Surface { TimerScreen(listOf(timer), onChange = {}, onRemove = {}) } } }

        assertFalse("running", ringPixels().contentEquals(ringPixelsLater()))

        timer = running.toggle(System.currentTimeMillis())
        rule.mainClock.advanceTimeBy(1_000)
        assertArrayEquals("paused", ringPixels(), ringPixelsLater())
    }

    private fun arc(shift: Float) = PathMeasure().apply {
        val path = Path()
        path.wavyArc(Offset.Zero, radius = 100f, amplitude = 10f, waves = 4, sweep = 90f, shift = shift)
        setPath(path, forceClosed = false)
    }

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.01f)
        assertEquals(expected.y, actual.y, 0.01f)
    }

    private fun ringPixelsLater(): IntArray {
        Thread.sleep(300)
        rule.mainClock.advanceTimeBy(300)
        return ringPixels()
    }

    /** The upper part of the screen's right half, where the ring is but not the texts. */
    private fun ringPixels(): IntArray {
        val image = rule.onRoot().captureToImage()
        return image.toPixelMap(startX = image.width * 3 / 4, width = image.width / 4, height = image.height / 4).buffer
    }
}
