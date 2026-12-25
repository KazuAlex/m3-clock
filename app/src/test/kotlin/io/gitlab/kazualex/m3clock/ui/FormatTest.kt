// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.TimerPreset
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class FormatTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun times() {
        assertEquals("06:05", formatTime(6 * 60 + 5))
        assertEquals("8 h", formatDuration(480))
        assertEquals("7 h 45", formatDuration(465))
        assertEquals("06:12", formatCountdown(372_000))
        assertEquals("the last second counts until it is over", "00:01", formatCountdown(1))
        assertEquals("1:00:00", formatCountdown(3_600_000))
        assertEquals("0:42", formatShortCountdown(41_001))
        assertEquals("1:00", formatShortCountdown(60_000))
        assertEquals("01:01,24", formatLap(61_240, ','))
    }

    @Test
    fun spans_areRoundedUpToTheMinute() {
        assertEquals("1 min", context.span(1))
        assertEquals("1 min", context.span(60_000))
        assertEquals("8 h 3 min", context.span(8 * 3_600_000L + 2 * 60_000 + 1))
        assertEquals("1 day 2 h", context.span(26 * 3_600_000L))
    }

    @Test
    fun repeats() {
        fun repeat(vararg days: DayOfWeek) = context.repeatText(days.toSet(), Locale.ENGLISH)
        assertEquals("Once", repeat())
        assertEquals("Weekends", repeat(SUNDAY, SATURDAY))
        assertEquals("Mon, Fri", repeat(FRIDAY, MONDAY))
        assertEquals("Every day", repeat(*DayOfWeek.entries.toTypedArray()))
    }

    @Test
    @Config(qualifiers = "fr")
    fun repeats_inFrench() = assertEquals("Lun, Ven", context.repeatText(setOf(MONDAY, FRIDAY), Locale.FRENCH))

    @Test
    @Config(qualifiers = "de")
    fun repeats_inGerman() = assertEquals("Mo, Fr", context.repeatText(setOf(MONDAY, FRIDAY), Locale.GERMAN))

    @Test
    fun timerNames() {
        fun name(millis: Long, preset: TimerPreset? = null) =
            context.nameOf(CountdownTimer.started(0, millis, preset).addMinute(0))
        assertEquals("5m timer", name(300_000))
        assertEquals("1h 30s timer", name(3_630_000))
        assertEquals("Pasta, 9m", name(540_000, TimerPreset.Pasta))
    }

    @Test
    @Config(qualifiers = "fr")
    fun timerNames_inFrench() =
        assertEquals("Minuteur 1 h 30 min", context.nameOf(CountdownTimer.started(0, 5_400_000)))

    @Test
    fun cityOffsets() {
        val evening = Instant.parse("2026-01-15T22:00:00Z").toEpochMilli()
        val paris = ZoneId.of("Europe/Paris")
        fun offset(zone: String) = context.offsetAndDayText(ZoneId.of(zone), evening, paris)

        assertEquals("+8 h, tomorrow", offset("Asia/Tokyo"))
        assertEquals("+4 h 30, tomorrow", offset("Asia/Kolkata"))
        assertEquals("−6 h", offset("America/New_York"))
        assertEquals("Same time", offset("Europe/Madrid"))
        assertEquals("+8 h", context.offsetText(ZoneId.of("Asia/Tokyo"), evening, paris))
    }

    @Test
    fun utcOffsets() {
        assertEquals("UTC+3", formatUtcOffset(180))
        assertEquals("UTC−3:30", formatUtcOffset(-210))
        assertEquals("UTC+0", formatUtcOffset(0))
    }
}
