// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmTest {
    private val now = at("2026-12-21T06:00")
    private val alarm = Alarm(hour = 6, minute = 45)

    private fun ringing(alarm: Alarm = this.alarm) =
        AppState().saveAlarm(alarm, now, PARIS).advance(at("2026-12-21T06:45"), PARIS).state

    @Test
    fun onceAlarm_ringsTodayOrTomorrow() {
        assertEquals(at("2026-12-21T06:45"), alarm.nextAfter(now, PARIS))
        assertEquals(at("2026-12-22T06:45"), alarm.nextAfter(at("2026-12-21T06:45"), PARIS))
    }

    @Test
    fun repeatingAlarm_ringsOnItsDays() {
        val alarm = alarm.copy(days = setOf(MONDAY, FRIDAY))
        assertEquals(at("2026-12-25T06:45"), alarm.nextAfter(at("2026-12-21T07:00"), PARIS))
        assertEquals(at("2026-12-28T06:45"), alarm.copy(days = setOf(MONDAY)).nextAfter(at("2026-12-21T07:00"), PARIS))
    }

    @Test
    fun alarmKeepsItsTimeAcrossDaylightSaving() {
        // Clocks go forward on 2027-03-28 in Paris.
        assertEquals(at("2027-03-28T06:45"), alarm.nextAfter(at("2027-03-27T20:00"), PARIS))
        // 02:30 does not exist that night: the alarm still rings, an hour later.
        assertEquals(at("2027-03-28T03:30"), Alarm(hour = 2, minute = 30).nextAfter(at("2027-03-27T20:00"), PARIS))
    }

    @Test
    fun saving_givesNewIdsAndSortsByTime() {
        val state = AppState()
            .saveAlarm(Alarm(hour = 9), now, PARIS)
            .saveAlarm(Alarm(hour = 7), now, PARIS)
            .saveAlarm(Alarm(id = 1, hour = 5), now, PARIS)

        assertEquals(listOf(1 to 5, 2 to 7), state.alarms.map { it.id to it.hour })
    }

    @Test
    fun beforeItsTime_nothingRings() {
        val state = AppState().saveAlarm(alarm, now, PARIS)
        assertEquals(state, state.advance(at("2026-12-21T06:44"), PARIS).state)
    }

    @Test
    fun onceAlarm_ringsThenTurnsOff() {
        val state = ringing()
        assertEquals(1, state.ringingAlarm?.alarm?.id)
        assertFalse(state.alarms.single().enabled)
        assertNull(state.alarms.single().nextAt)
    }

    @Test
    fun repeatingAlarm_ringsAndStaysOn() {
        val state = ringing(alarm.copy(days = setOf(MONDAY)))
        assertTrue(state.isRinging)
        assertTrue(state.alarms.single().enabled)
        assertEquals(at("2026-12-28T06:45"), state.alarms.single().nextAt)
    }

    @Test
    fun simultaneousAlarms_ringOneAfterTheOther() {
        val state = AppState().saveAlarm(alarm, now, PARIS).saveAlarm(alarm, now, PARIS)
            .advance(at("2026-12-21T06:45"), PARIS).state

        assertEquals(1, state.ringingAlarm?.alarm?.id)
        assertEquals(2, state.dismiss(1).ringingAlarm?.alarm?.id)
        assertFalse(state.dismiss(1).dismiss(2).isRinging)
    }

    @Test
    fun alarmLongPast_isReportedAsMissed() {
        val result = AppState().saveAlarm(alarm, now, PARIS).advance(at("2026-12-21T09:00"), PARIS)
        assertFalse(result.state.isRinging)
        assertEquals(listOf(1), result.missed.map { it.id })
    }

    @Test
    fun snooze_ringsAgainUntilTheLimit() {
        var state = ringing(alarm.copy(snooze = Snooze(minutes = 5, maxTimes = 1)))
        state = state.snooze(1, at("2026-12-21T06:46"))
        assertFalse(state.isRinging)
        assertEquals(at("2026-12-21T06:51"), state.nextAlarmAt)

        state = state.advance(at("2026-12-21T06:51"), PARIS).state
        assertTrue(state.isRinging)
        assertFalse(state.ringingAlarm!!.canSnooze)
        assertEquals("a snooze that is not allowed does nothing", state, state.snooze(1, at("2026-12-21T06:52")))
    }

    @Test
    fun unlimitedSnooze_neverRunsOut() {
        var state = ringing(alarm.copy(snooze = Snooze(maxTimes = null)))
        repeat(20) { i ->
            val time = at("2026-12-21T07:00") + i * 20 * MINUTE
            state = state.snooze(1, time).advance(time + 10 * MINUTE, PARIS).state
            assertTrue(state.isRinging)
        }
    }

    @Test
    fun stoppedAlarm_isOverOnceTheUserIsAwake() {
        val stopped = ringing().stopRinging(1, now)
        assertFalse(stopped.isRinging)
        assertEquals(1, stopped.shownAlarm?.alarm?.id)
        assertEquals("a double tap does not answer", stopped, stopped.confirmAwake(now + 300).snooze(1, now + 300))
        assertTrue(stopped.confirmAwake(now + 1_000).active.isEmpty())
        assertEquals("nothing to stop", stopped, stopped.stopRinging(1, now + 1_000))
    }

    @Test
    fun withoutAnswer_theAlarmIsSnoozed() {
        val stopped = ringing(alarm.copy(snooze = Snooze(minutes = 5, maxTimes = 1))).stopRinging(1, now)
        val end = now + ANSWER_LIMIT
        assertEquals(end, stopped.nextOtherEventAt(now, PARIS))
        assertEquals(stopped, stopped.advance(end - 1, PARIS).state)

        val snoozed = stopped.advance(end, PARIS).state
        assertNull(snoozed.shownAlarm)
        assertEquals(end + 5 * MINUTE, snoozed.nextAlarmAt)
        assertEquals(snoozed, snoozed.advance(end, PARIS).state)
        assertEquals("as with the button", stopped.snooze(1, end).active, snoozed.active)

        // No snooze left: it rings again right away.
        val again = snoozed.advance(end + 5 * MINUTE, PARIS).state.stopRinging(1, end + 6 * MINUTE)
        assertTrue(again.advance(end + 7 * MINUTE, PARIS).state.isRinging)
    }

    @Test
    fun withoutAnswer_theAlarmGoesOnWhateverTheClock() {
        val stopped = ringing().stopRinging(1, now)
        assertNull("the clock went back", stopped.advance(now - 60 * MINUTE, PARIS).state.shownAlarm)
        val late = stopped.advance(now + 60 * MINUTE, PARIS)
        assertEquals("the phone was off", listOf(1), late.missed.map { it.id })
    }

    @Test
    fun oneAnswer_isEnoughForSeveralAlarms() {
        val state = AppState().saveAlarm(alarm, now, PARIS).saveAlarm(alarm, now, PARIS)
            .advance(at("2026-12-21T06:45"), PARIS).state.stopRinging(1, now)
        assertEquals("the second one rings first", 2, state.shownAlarm?.alarm?.id)
        assertTrue(state.stopRinging(2, now).confirmAwake(now + 1_000).active.isEmpty())
    }

    @Test
    fun ringingForTooLong_isMissed() {
        val state = ringing(alarm.copy(alert = Alert(stopAfterMinutes = 5)))
        assertEquals(at("2026-12-21T06:50"), state.nextOtherEventAt(at("2026-12-21T06:46"), PARIS))
        assertTrue(state.advance(at("2026-12-21T06:49"), PARIS).state.isRinging)

        val missed = state.advance(at("2026-12-21T06:50"), PARIS)
        assertTrue(missed.state.active.isEmpty())
        assertEquals(listOf(1), missed.missed.map { it.id })
    }

    @Test
    fun withoutLimit_ringsUntilDismissed() {
        val state = ringing(alarm.copy(alert = Alert(stopAfterMinutes = null)))
        assertTrue(state.advance(at("2026-12-21T12:00"), PARIS).state.isRinging)
    }

    @Test
    fun deletingOrEditing_doesNotEscapeTheChallenge() {
        val state = ringing(alarm.copy(challenge = Challenge(ChallengeType.Math)))
        assertTrue(state.deleteAlarm(1).isRinging)
        assertEquals(
            ChallengeType.Math,
            state.saveAlarm(alarm.copy(id = 1), now, PARIS).ringingAlarm?.alarm?.challenge?.type
        )
    }

    @Test
    fun restartingThePhone_doesNotStopTheAlarm() {
        val now = at("2026-12-21T06:47")
        val restarted = ringing().restarted(now)
        assertEquals("rings through a new system alarm", now, restarted.nextAlarmAt)
        assertTrue(restarted.advance(now, PARIS).state.isRinging)
    }

    @Test
    fun restartingThePhone_doesNotAnswerTheQuestion() {
        val restartedAt = now + 2 * MINUTE
        val lastTime = ringing(alarm.copy(snooze = Snooze(enabled = false))).stopRinging(1, now).restarted(restartedAt)
        assertEquals("rings through a new system alarm", restartedAt, lastTime.nextAlarmAt)

        val snoozed = ringing().stopRinging(1, now).restarted(restartedAt).advance(restartedAt, PARIS).state
        assertEquals(restartedAt + 10 * MINUTE, snoozed.nextAlarmAt)
    }

    @Test
    fun changingTimeZone_movesAlarms() {
        val state = AppState().saveAlarm(alarm, now, PARIS).rescheduled(now, java.time.ZoneId.of("Asia/Tokyo"))
        // 06:00 in Paris is 14:00 in Tokyo, where the next 06:45 is 16 h 45 min away.
        assertEquals(now + (16 * 60 + 45) * MINUTE, state.nextAlarmAt)
    }

    @Test
    fun preview_ringsWithoutTouchingTheList() {
        val state = AppState().previewAlarm(alarm, now)
        assertTrue(state.ringingAlarm!!.alarm.isPreview)
        assertTrue(state.alarms.isEmpty())
        val end = state.copy(active = state.active.map { it.copy(snoozesLeft = 0) }).advance(now + RING_LIMIT, PARIS)
        assertTrue("a preview is never missed", end.missed.isEmpty() && end.state.active.isEmpty())
    }

    private val weekly = alarm.copy(id = 1, days = setOf(MONDAY, FRIDAY))
    private val paused = AppState(listOf(weekly)).pauseAlarm(1, LocalDate.of(2026, 12, 31), now, PARIS)

    @Test
    fun pausedAlarm_staysSilentUntilItsDay() {
        val alarm = paused.alarms.single()
        assertEquals(at("2027-01-01T06:45"), alarm.nextAt)
        assertTrue(alarm.isPausedAt(at("2026-12-30T23:59"), PARIS))
        assertFalse(alarm.isPausedAt(at("2026-12-31T00:00"), PARIS))
        assertEquals(paused, paused.advance(at("2026-12-28T07:00"), PARIS).state)
    }

    @Test
    fun pausedAlarm_ringsAgainThenForgetsThePause() {
        val state = paused.advance(at("2027-01-01T06:45"), PARIS).state
        assertTrue(state.isRinging)
        assertNull(state.alarms.single().pausedUntil)
        assertEquals(at("2027-01-04T06:45"), state.alarms.single().nextAt)
    }

    @Test
    fun anotherTimeZone_keepsThePause() {
        val newYork = ZoneId.of("America/New_York")
        val alarm = paused.rescheduled(now, newYork).alarms.single()
        assertEquals(at("2027-01-01T12:45"), alarm.nextAt)
    }

    @Test
    fun resumingOrTurningOff_endsThePause() {
        val resumed = paused.pauseAlarm(1, null, now, PARIS).alarms.single()
        assertEquals(at("2026-12-21T06:45"), resumed.nextAt)
        assertEquals(resumed, paused.setAlarmEnabled(1, true, now, PARIS).alarms.single())

        val off = paused.setAlarmEnabled(1, false, now, PARIS).alarms.single()
        assertNull(off.pausedUntil)
        assertNull(off.nextAt)
    }

    @Test
    fun alarmThatNoLongerRepeats_isNoLongerPaused() {
        val state = paused.saveAlarm(paused.alarms.single().copy(days = emptySet()), now, PARIS)
        assertNull(state.alarms.single().pausedUntil)
        assertEquals(at("2026-12-21T06:45"), state.alarms.single().nextAt)
    }

    @Test
    fun pause_startsTomorrowOnceTheAlarmHasRung() {
        val today = LocalDate.of(2026, 12, 21)
        assertEquals(today, weekly.pauseStart(now, PARIS))
        assertEquals(today.plusDays(1), weekly.pauseStart(at("2026-12-21T06:45"), PARIS))
        assertEquals(2, weekly.skippedBetween(today, today.plusDays(7)))
        assertEquals(0, weekly.skippedBetween(today.plusDays(1), today.plusDays(4)))
    }

    private val skipped = AppState().saveAlarm(weekly, now, PARIS).skipAlarm(1, now, PARIS)

    @Test
    fun skippedAlarm_missesOneRingOnly() {
        val alarm = skipped.alarms.single()
        assertEquals(at("2026-12-21T06:45"), alarm.skippedAt)
        assertEquals(at("2026-12-25T06:45"), alarm.nextAt)
        assertTrue(alarm.isSkippingAt(at("2026-12-21T06:44"), PARIS))
        assertEquals(skipped, skipped.advance(at("2026-12-21T06:45"), PARIS).state)
    }

    @Test
    fun skippedAlarm_isAsBeforeOnceThatRingIsPast() {
        val alarm = skipped.alarms.single()
        val later = at("2026-12-21T06:45")
        assertFalse(alarm.isPausedAt(later, PARIS))
        assertFalse(alarm.isSkippingAt(later, PARIS))
        assertEquals(at("2026-12-25T06:45"), alarm.nextAfter(later, PARIS))

        val rung = skipped.advance(at("2026-12-25T06:45"), PARIS).state
        assertTrue(rung.isRinging)
        assertNull(rung.alarms.single().skippedAt)
        assertNull(rung.alarms.single().pausedUntil)
    }

    @Test
    fun skippingAgainLater_skipsTheFollowingRing() {
        val later = at("2026-12-21T07:00")
        val alarm = skipped.skipAlarm(1, later, PARIS).alarms.single()
        assertEquals(at("2026-12-25T06:45"), alarm.skippedAt)
        assertEquals(at("2026-12-28T06:45"), alarm.nextAt)
    }

    @Test
    fun skip_takesThePlaceOfAPauseAndTurnsTheAlarmOn() {
        assertEquals(skipped, paused.skipAlarm(1, now, PARIS))
        val off = skipped.setAlarmEnabled(1, false, now, PARIS)
        assertNull(off.alarms.single().skippedAt)
        assertEquals(skipped, off.skipAlarm(1, now, PARIS))
    }

    @Test
    fun pausingOrResuming_endsTheSkip() {
        val resumed = skipped.setAlarmEnabled(1, true, now, PARIS).alarms.single()
        assertNull(resumed.skippedAt)
        assertEquals(at("2026-12-21T06:45"), resumed.nextAt)
        assertEquals(paused, skipped.pauseAlarm(1, LocalDate.of(2026, 12, 31), now, PARIS))
    }

    @Test
    fun alarmThatRingsOnce_cannotBeSkipped() {
        val state = AppState().saveAlarm(alarm, now, PARIS)
        assertEquals(state, state.skipAlarm(1, now, PARIS))
    }

    @Test
    fun savedSkip_followsTheNewTimeAndDays() {
        val alarm = skipped.alarms.single()
        // 05:00 is already past today: the next ring is the one of Friday.
        val earlier = skipped.saveAlarm(alarm.copy(hour = 5, minute = 0), now, PARIS).alarms.single()
        assertEquals(at("2026-12-25T05:00"), earlier.skippedAt)
        assertEquals(at("2026-12-28T05:00"), earlier.nextAt)

        val once = skipped.saveAlarm(alarm.copy(days = emptySet()), now, PARIS).alarms.single()
        assertNull(once.skippedAt)
        assertNull(once.pausedUntil)
        assertEquals(at("2026-12-21T06:45"), once.nextAt)
    }

    @Test
    fun savedAlarm_forgetsASkipThatIsOver() {
        val later = at("2026-12-21T07:00")
        val moved = skipped.saveAlarm(skipped.alarms.single().copy(hour = 8), later, PARIS).alarms.single()
        assertNull(moved.skippedAt)
        assertNull(moved.pausedUntil)
        assertEquals(at("2026-12-21T08:45"), moved.nextAt)
    }

    @Test
    fun anotherTimeZone_movesTheSkipToTheSameRingThere() {
        val newYork = ZoneId.of("America/New_York")
        val alarm = skipped.rescheduled(now, newYork).alarms.single()
        assertEquals(at("2026-12-21T12:45"), alarm.skippedAt)
        assertEquals(at("2026-12-25T12:45"), alarm.nextAt)
    }

    private val early = at("2026-12-21T04:00")
    private val planned = AppState().saveAlarm(weekly, early, PARIS)

    @Test
    fun alarmThatRepeats_isAnnouncedTwoHoursBefore() {
        assertNull(planned.upcomingAlarm(at("2026-12-21T04:44")))
        assertEquals(at("2026-12-21T04:45"), planned.nextOtherEventAt(early, PARIS))
        assertEquals(1, planned.upcomingAlarm(at("2026-12-21T04:45"))?.id)
        assertNull(planned.nextOtherEventAt(at("2026-12-21T04:45"), PARIS))
        assertEquals(planned, planned.advance(at("2026-12-21T04:45"), PARIS).state)
        assertNull("it rings", planned.upcomingAlarm(at("2026-12-21T06:45")))
    }

    @Test
    fun onlyTheNextAlarm_isAnnouncedAndOnlyIfItRepeats() {
        assertNull(AppState().saveAlarm(alarm, now, PARIS).upcomingAlarm(now))
        val withOnce = planned.saveAlarm(alarm.copy(minute = 30), now, PARIS)
        assertNull(withOnce.upcomingAlarm(now))
        val later = withOnce.advance(at("2026-12-21T06:30"), PARIS).state
        assertEquals(1, later.upcomingAlarm(at("2026-12-21T06:30"))?.id)

        val snoozed = later.snooze(2, at("2026-12-21T06:31"))
        assertNull(snoozed.upcomingAlarm(at("2026-12-21T06:31")))
    }

    @Test
    fun ringSkippedFromItsNotification_canBeUndoneUntilItsTime() {
        val skipped = planned.skipFromNotice(1, now, PARIS)
        assertEquals(at("2026-12-25T06:45"), skipped.nextAlarmAt)
        assertEquals(1, skipped.noticedSkip(now, PARIS)?.id)
        assertNull(skipped.upcomingAlarm(now))
        assertEquals(at("2026-12-21T06:45"), skipped.nextOtherEventAt(now, PARIS))
        assertEquals(skipped, skipped.advance(at("2026-12-21T06:44"), PARIS).state)

        assertEquals(planned, skipped.undoNoticedSkip(now, PARIS))

        val over = skipped.advance(at("2026-12-21T06:45"), PARIS).state
        assertNull(over.skipNotice)
        assertFalse(over.isRinging)
        assertEquals(over, over.undoNoticedSkip(at("2026-12-21T06:45"), PARIS))
    }

    @Test
    fun notificationOutOfDate_skipsNothing() {
        assertEquals(planned, planned.skipFromNotice(1, early, PARIS))
        val rung = planned.advance(at("2026-12-21T06:45"), PARIS).state
        assertEquals(rung, rung.skipFromNotice(1, at("2026-12-21T06:45"), PARIS))
    }

    @Test
    fun ringSkippedInTheApp_hasNoNotification() {
        val skipped = planned.skipAlarm(1, now, PARIS)
        assertNull(skipped.noticedSkip(now, PARIS))
        assertNull(skipped.upcomingAlarm(now))
    }

    private val reminder = Alarm(hour = 9, label = "Dentist", date = LocalDate.of(2026, 12, 28))
    private val reminded = AppState().saveAlarm(reminder, now, PARIS)

    @Test
    fun reminder_ringsOnItsDayThenLeavesTheList() {
        assertEquals(at("2026-12-28T09:00"), reminded.nextAlarmAt)
        val before = at("2026-12-28T08:59")
        assertEquals(reminded, reminded.advance(before, PARIS).state)

        val state = reminded.advance(at("2026-12-28T09:00"), PARIS).state
        assertTrue(state.isRinging)
        assertTrue(state.alarms.isEmpty())
        assertEquals(state, state.advance(at("2026-12-28T09:00"), PARIS).state)
    }

    @Test
    fun reminder_isSnoozedButDoesNotAskWhetherTheUserIsAwake() {
        val rang = at("2026-12-28T09:00")
        val snoozed = reminded.advance(rang, PARIS).state.snooze(1, rang)
        assertEquals(rang + 10 * MINUTE, snoozed.nextAlarmAt)

        val again = snoozed.advance(rang + 10 * MINUTE, PARIS).state
        assertTrue(again.isRinging)
        assertTrue(again.stopRinging(1, rang + 11 * MINUTE).active.isEmpty())
    }

    @Test
    fun reminderMissedWhileThePhoneWasOff_isReported() {
        val advanced = reminded.advance(at("2026-12-28T10:00"), PARIS)
        assertEquals(listOf("Dentist"), advanced.missed.map { it.label })
        assertTrue(advanced.state.alarms.isEmpty())
        assertFalse(advanced.state.isRinging)
    }

    @Test
    fun reminderOfThePast_cannotBeTurnedOn() {
        val later = at("2026-12-29T07:00")
        assertNull(reminder.nextAfter(later, PARIS))
        val off = reminded.setAlarmEnabled(1, false, now, PARIS)
        assertNull(off.nextAlarmAt)
        assertFalse(off.setAlarmEnabled(1, true, later, PARIS).alarms.single().enabled)
        assertTrue(off.setAlarmEnabled(1, true, now, PARIS).alarms.single().enabled)
    }

    @Test
    fun reminderThatATimeChangeMovesToThePast_isNotForgotten() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val landed = at("2026-12-28T01:10")
        val moved = reminded.rescheduled(landed, tokyo)
        assertEquals(at("2026-12-28T01:00"), moved.nextAlarmAt)
        assertTrue(moved.advance(landed, tokyo).state.isRinging)
    }

    @Test
    fun reminders_areSortedByDay() {
        val state = AppState()
            .saveAlarm(reminder.copy(label = "Late", hour = 8, date = reminder.date?.plusDays(1)), now, PARIS)
            .saveAlarm(reminder.copy(label = "Noon", hour = 12), now, PARIS)
            .saveAlarm(reminder, now, PARIS)
            .saveAlarm(alarm, now, PARIS)
        assertEquals(listOf("Dentist", "Noon", "Late"), state.reminders.map { it.label })
    }

    @Test
    fun alarmAddedWhileAReminderIsSnoozed_doesNotReplaceIt() {
        val rang = at("2026-12-28T09:00")
        val state = reminded.advance(rang, PARIS).state.snooze(1, rang).saveAlarm(alarm, rang, PARIS)
        assertEquals(2, state.alarms.single().id)
    }
}
