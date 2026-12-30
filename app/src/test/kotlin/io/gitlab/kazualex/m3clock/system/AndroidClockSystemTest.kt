// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.model.TimerPreset
import java.time.DayOfWeek
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(AndroidJUnit4::class)
class AndroidClockSystemTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val system = AndroidClockSystem(context)
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000
    private val planned get() = shadowOf(context.getSystemService<AlarmManager>()!!).scheduledAlarms

    @Before
    fun allowEverything() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun apply(state: AppState) = system.apply(state, now, zone, isBoot = true)

    private fun ringing(alarm: Alarm): Notification {
        val state = AppState().previewAlarm(alarm, now)
        return ClockNotifications(context).foreground(state, now)!!.second
    }

    private fun actions(notification: Notification) = notification.actions.map { it.title.toString() }

    private fun shown() = shadowOf(context.getSystemService<NotificationManager>()!!).allNotifications

    private fun titles() = shown().map { it.extras.getString(Notification.EXTRA_TITLE) }.toSet()

    @Test
    fun nextAlarm_isPlannedAsAnAlarmClockThenCancelled() {
        apply(AppState(listOf(Alarm(1, nextAt = now + 5_000), Alarm(2, nextAt = now + 9_000))))
        val alarm = planned.single()
        assertEquals(now + 5_000, alarm.triggerAtMs)
        assertNotNull("shown in the status bar", alarm.alarmClockInfo)

        apply(AppState())
        assertTrue(planned.isEmpty())
    }

    @Test
    fun alarmAndTimer_arePlannedSeparately() {
        apply(AppState(listOf(Alarm(1, nextAt = now + 5_000)), timers = listOf(CountdownTimer.started(now, 60_000))))
        assertEquals(setOf(now + 5_000, now + 60_000), planned.map { it.triggerAtMs }.toSet())
    }

    @Test
    fun ringingAlarm_opensOverTheLockScreen() {
        val notification = ringing(Alarm(label = "Work"))
        assertNotNull(notification.fullScreenIntent)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertEquals(listOf("Snooze", "Dismiss"), actions(notification))
    }

    @Test
    fun alarmAlreadyOnTheScreen_isNotCoveredByItsNotification() {
        val state = AppState().previewAlarm(Alarm(), now)
        val (_, notification) = ClockNotifications(context).foreground(state, now, isAlarmSeen = true)!!
        assertNull(notification.fullScreenIntent)
        val channel = context.getSystemService<NotificationManager>()!!.getNotificationChannel(notification.channelId)
        assertTrue(channel.importance < NotificationManager.IMPORTANCE_HIGH)
    }

    @Test
    fun ringingAlarmWithChallenge_cannotBeDismissedFromTheNotification() {
        val notification = ringing(Alarm(challenge = Challenge(ChallengeType.Math)))
        assertEquals(listOf("Snooze", "Solve to dismiss"), actions(notification))
        assertTrue(shadowOf(notification.actions[1].actionIntent).isActivityIntent)
    }

    @Test
    fun alarmStoppedFromItsNotification_opensTheQuestion() {
        val ringing = AppState().previewAlarm(Alarm(label = "Work"), now)
        val stopped = ClockAction.DismissAlarm.changeFor(Alarm.PREVIEW_ID)(ringing, now, zone)
        apply(stopped)
        val notification = shown().single()
        assertEquals("Are you awake?", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(listOf("I'm up", "Snooze"), actions(notification))
        assertNotNull(notification.fullScreenIntent)
        assertEquals(now + 60_000, planned.single().triggerAtMs)

        apply(ClockAction.ConfirmAwake.changeFor(0)(stopped, now + 1_000, zone))
        assertTrue(shown().isEmpty())
    }

    @Test
    fun alarmThatRingsSoon_isSkippedThenBackFromItsNotification() {
        // It is 09:00 in Paris.
        val everyDay = Alarm(hour = 10, label = "Work", days = DayOfWeek.entries.toSet())
        val state = AppState().saveAlarm(everyDay, now, zone)
        apply(state)
        val upcoming = shown().single()
        assertEquals("Work", upcoming.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Rings in 1 h 0 min", upcoming.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(listOf("Skip this time"), actions(upcoming))
        val channel = context.getSystemService<NotificationManager>()!!.getNotificationChannel(upcoming.channelId)
        assertNull("silent", channel.sound)

        val (skip, id) = ClockAction.from(shadowOf(upcoming.actions.single().actionIntent).savedIntent)!!
        val skipped = skip.changeFor(id)(state, now, zone)
        apply(skipped)
        val notification = shown().single()
        assertEquals("Work skipped", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Rings again tomorrow", notification.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(listOf("Undo"), actions(notification))
        assertEquals("to remove it", setOf(now + 3_600_000, now + 90_000_000), planned.map { it.triggerAtMs }.toSet())

        val (undo, sameId) = ClockAction.from(shadowOf(notification.actions.single().actionIntent).savedIntent)!!
        assertEquals(state, undo.changeFor(sameId)(skipped, now, zone))
    }

    @Test
    fun alarmThatRingsLater_isAnnouncedByAWakeUp() {
        val everyDay = Alarm(hour = 12, days = DayOfWeek.entries.toSet())
        apply(AppState().saveAlarm(everyDay, now, zone))
        assertTrue(shown().isEmpty())
        assertEquals(setOf(now + 3_600_000, now + 3 * 3_600_000), planned.map { it.triggerAtMs }.toSet())
    }

    @Test
    fun timerAndStopwatch_haveTheirNotification() {
        val timer = CountdownTimer.started(now, 60_000, TimerPreset.Tea)
        apply(AppState(timers = listOf(timer), stopwatch = Stopwatch(startedAt = now, laps = listOf(5L))))
        assertEquals(setOf("Tea, 1m", "Lap 2"), titles())

        apply(AppState())
        assertTrue(shown().isEmpty())
    }

    @Test
    fun eachTimer_hasItsNotification() {
        val both = AppState().startTimer(now, 60_000).startTimer(now, 30_000)
        val (short, long) = both.timers
        apply(both)
        assertEquals(setOf("1m timer", "30s timer"), titles())
        val pause = shown().first { it.extras.getString(Notification.EXTRA_TITLE) == "30s timer" }.actions.first()
        assertEquals(
            ClockAction.ToggleTimer to short.id,
            ClockAction.from(shadowOf(pause.actionIntent).savedIntent)
        )

        apply(both.changeTimer(short.id) { copy(phase = CountdownTimer.Phase.Done, ringingSince = now) })
        assertEquals(setOf("1m timer", "Time's up"), titles())

        apply(both.changeTimer(short.id) { reset() })
        assertEquals("nothing to say about a timer that is reset", setOf("1m timer"), titles())

        apply(both.removeTimer(long.id))
        assertEquals(setOf("30s timer"), titles())
    }

    @Test
    fun service_followsARingingTimerFirst() {
        val state = AppState().startTimer(now, 60_000).startTimer(now, 30_000)
        fun title(state: AppState) =
            ClockNotifications(context).foreground(state, now)?.second?.extras?.getString(Notification.EXTRA_TITLE)
        assertEquals("1m timer", title(state))

        val ringing = state.changeTimer(state.timers.first().id) {
            copy(phase = CountdownTimer.Phase.Done, ringingSince = now)
        }
        assertEquals("Time's up", title(ringing))
        assertNull(title(state.run { copy(timers = timers.map { it.toggle(now) }) }))
    }

    @Test
    @Config(qualifiers = "fr")
    fun notifications_areTranslated() =
        assertEquals(listOf("Repousser", "Arrêter"), actions(ringing(Alarm(label = "Travail"))))

    @Test
    fun actions_keepTheirAlarm() {
        val intent = shadowOf(ClockAction.DismissAlarm.pendingIntent(context, 12)).savedIntent
        assertEquals(ClockAction.DismissAlarm to 12, ClockAction.from(intent))
        assertNull(ClockAction.from(intent.setAction("other")))
    }
}
