// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import io.gitlab.kazualex.m3clock.model.CountdownTimer.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimersTest {
    @Test
    fun digits_readLikeAMicrowave() {
        assertEquals(0, timerDigitsToMillis(""))
        assertEquals(90_000, timerDigitsToMillis("130"))
        assertEquals(9 * MINUTE, timerDigitsToMillis("900"))
        assertEquals((12 * 3600 + 34 * 60 + 56) * 1000L, timerDigitsToMillis("123456"))
    }

    @Test
    fun timer_pausesAndResumes() {
        val paused = CountdownTimer().start(0, 60_000).toggle(20_000)
        assertEquals(40_000, paused.leftAt(999_999))

        val resumed = paused.toggle(100_000)
        assertEquals(30_000, resumed.leftAt(110_000))
    }

    @Test
    fun addMinute_worksInEveryPhase() {
        val running = CountdownTimer().start(0, 60_000)
        assertEquals(100_000, running.addMinute(20_000).leftAt(20_000))
        assertEquals("the ring never goes past full", 100_000, running.addMinute(20_000).total)
        assertEquals(100_000, running.toggle(20_000).addMinute(0).leftAt(0))
        assertEquals(60_000, running.copy(phase = Phase.Done).addMinute(5_000).leftAt(5_000))
    }

    @Test
    fun timer_ringsAtTheEndThenStops() {
        val state = AppState(timer = CountdownTimer().start(0, 60_000))
        assertEquals(60_000L, state.nextOtherEventAt(0, PARIS))

        val done = state.advance(60_000, PARIS).state
        assertEquals(Phase.Done, done.timer.phase)
        assertTrue(done.isRinging)
        assertNull(done.timer.toggle(70_000).ringingSince)
        assertNull(done.advance(60_000 + RING_LIMIT, PARIS).state.timer.ringingSince)
        assertNull("too late to ring", state.advance(60_000 + LATE_LIMIT, PARIS).state.timer.ringingSince)
    }

    @Test
    fun stopwatch_countsOnlyWhileRunning() {
        val stopwatch = Stopwatch().toggle(0).toggle(1_000).toggle(5_000)
        assertEquals(1_500, stopwatch.elapsedAt(5_500))
        assertEquals("laps need a running stopwatch", Stopwatch(), Stopwatch().lap(10))
    }

    @Test
    fun laps_areRankedFromThree() {
        val two = Stopwatch(laps = listOf(100, 300)).lapResults()
        assertTrue(two.none { it.isFastest || it.isSlowest })

        val three = Stopwatch(laps = listOf(200, 300, 700)).lapResults()
        assertEquals(listOf(200L, 100L, 400L), three.map { it.time })
        assertEquals(2, three.single { it.isFastest }.number)
        assertEquals(3, three.single { it.isSlowest }.number)
    }

    @Test
    fun sums_matchTheirText() {
        MathLevel.entries.forEach { level ->
            repeat(200) {
                val sum = MathSum.random(level)
                val result = sum.text.split(" + ").sumOf { term ->
                    term.split(" × ").map(String::toInt).reduce(Int::times)
                }
                assertEquals(sum.text, result, sum.result)
                assertTrue("fits the three digits of the keypad", sum.result in 1..999)
            }
        }
    }
}
