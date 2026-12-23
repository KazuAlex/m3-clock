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
        apply(AppState(listOf(Alarm(1, nextAt = now + 5_000)), timer = CountdownTimer().start(now, 60_000)))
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
    fun timerAndStopwatch_haveTheirNotification() {
        val timer = CountdownTimer().start(now, 60_000, TimerPreset.Tea)
        apply(AppState(timer = timer, stopwatch = Stopwatch(startedAt = now, laps = listOf(5L))))
        assertEquals(setOf("Tea", "Lap 2"), shown().map { it.extras.getString(Notification.EXTRA_TITLE) }.toSet())

        apply(AppState())
        assertTrue(shown().isEmpty())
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
