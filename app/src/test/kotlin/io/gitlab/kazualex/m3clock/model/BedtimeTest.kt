// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BedtimeTest {
    private val bedtime = Bedtime(nights = setOf(MONDAY, TUESDAY), reminder = true, doNotDisturb = true)

    @Test
    fun mode_isOnDuringChosenNights() {
        assertNull(bedtime.activeUntil(at("2026-12-21T22:44"), PARIS))
        assertEquals(at("2026-12-22T06:45"), bedtime.activeUntil(at("2026-12-21T22:45"), PARIS))
        assertEquals(at("2026-12-22T06:45"), bedtime.activeUntil(at("2026-12-22T06:44"), PARIS))
        assertNull(bedtime.activeUntil(at("2026-12-22T06:45"), PARIS))
        assertNull("Wednesday is not chosen", bedtime.activeUntil(at("2026-12-23T23:00"), PARIS))
        assertNull(bedtime.copy(doNotDisturb = false).activeUntil(at("2026-12-21T23:00"), PARIS))
    }

    @Test
    fun bedtimeAfterMidnight_belongsToTheEveningBefore() {
        val late = bedtime.copy(bed = 30, nights = setOf(FRIDAY))
        assertEquals(at("2026-12-26T06:45"), late.activeUntil(at("2026-12-26T01:00"), PARIS))
        assertNull(late.activeUntil(at("2026-12-25T01:00"), PARIS))
    }

    @Test
    fun startingEarly_lastsUntilWakeUp() {
        val now = at("2026-12-21T22:15")
        assertEquals(at("2026-12-22T06:45"), bedtime.startNow(now, PARIS).activeUntil(now, PARIS))
    }

    @Test
    fun skipping_onlySkipsOneNight() {
        val skipped = bedtime.skipTonight(at("2026-12-21T22:15"), PARIS)
        assertNull(skipped.activeUntil(at("2026-12-21T23:00"), PARIS))
        assertEquals(at("2026-12-23T06:45"), skipped.activeUntil(at("2026-12-22T23:00"), PARIS))
    }

    @Test
    fun turningOffDuringTheNight_endsIt() {
        val now = at("2026-12-22T01:00")
        assertNull(bedtime.startNow(now, PARIS).skipTonight(now, PARIS).activeUntil(now, PARIS))
    }

    @Test
    fun reminder_comesThirtyMinutesBeforeAndRepeats() {
        val state = AppState().withBedtime(bedtime, at("2026-12-21T12:00"), PARIS)
        assertEquals(at("2026-12-21T22:15"), state.bedtime.remindAt)

        val advanced = state.advance(at("2026-12-21T22:15"), PARIS)
        assertTrue(advanced.isBedtimeSoon)
        assertEquals(at("2026-12-22T22:15"), advanced.state.bedtime.remindAt)
        assertFalse(state.advance(at("2026-12-22T08:00"), PARIS).isBedtimeSoon)
    }

    @Test
    fun wakeUps_followTheNight() {
        assertEquals(at("2026-12-21T22:45"), bedtime.nextDoNotDisturbChange(at("2026-12-21T12:00"), PARIS))
        assertEquals(at("2026-12-22T06:45"), bedtime.nextDoNotDisturbChange(at("2026-12-21T22:45"), PARIS))
        assertNull(bedtime.copy(nights = emptySet()).nextDoNotDisturbChange(at("2026-12-21T12:00"), PARIS))
    }

    @Test
    fun duration_goesPastMidnight() {
        assertEquals(8 * 60, bedtime.duration)
        assertEquals(60, bedtime.copy(bed = 60, wake = 120).duration)
    }
}
