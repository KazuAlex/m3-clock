// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import io.gitlab.kazualex.m3clock.MainActivity
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Bedtime
import io.gitlab.kazualex.m3clock.model.nextOtherEventAt
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.widget.ClockWidgets
import java.time.ZoneId

class AndroidClockSystem(private val context: Context) : ClockSystem {
    private val alarmManager = context.getSystemService<AlarmManager>()!!
    private val notificationManager = context.getSystemService<NotificationManager>()!!
    private val notifications = ClockNotifications(context)

    override fun apply(state: AppState, now: Long, zone: ZoneId, isBoot: Boolean) {
        planAlarm(state.nextAlarmAt)
        planOtherEvent(state.nextOtherEventAt(now, zone))
        if (RingService.isNeeded(state) && !RingService.isRunning && !isBoot) startService()
        notifications.show(state, now, zone)
        ClockWidgets.update(context, state, now)
    }

    /** The kind of alarm the phone shows in its status bar, and never delays. */
    private fun planAlarm(time: Long?) {
        val intent = ClockAction.Tick.pendingIntent(context, ALARM_WAKE_UP)
        when {
            time == null -> alarmManager.cancel(intent)

            alarmManager.canBeExact() -> {
                val open = MainActivity.pendingIntent(context, Tab.Alarm)
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(time, open), intent)
            }

            else -> alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }

    private fun planOtherEvent(time: Long?) {
        val intent = ClockAction.Tick.pendingIntent(context, OTHER_WAKE_UP)
        when {
            time == null -> alarmManager.cancel(intent)
            alarmManager.canBeExact() -> alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
            else -> alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }

    private fun startService() {
        try {
            ContextCompat.startForegroundService(context, RingService.intent(context))
        } catch (e: IllegalStateException) {
            // Android refuses services started from the background, which only a running timer does
            // here. Its notification still shows, and the planned wake-up will make it ring.
            Log.w(TAG, "Could not start the service", e)
        }
    }

    override fun notifyMissed(alarm: Alarm) = notifications.showMissed(alarm)

    override fun notifyBedtimeSoon(bedtime: Bedtime) = notifications.showBedtimeSoon(bedtime)

    override fun canSetDoNotDisturb() = notificationManager.isNotificationPolicyAccessGranted

    override fun setDoNotDisturb(on: Boolean) {
        val priority = NotificationManager.INTERRUPTION_FILTER_PRIORITY
        if (on) {
            notificationManager.setInterruptionFilter(priority)
        } else if (notificationManager.currentInterruptionFilter == priority) {
            // Anything else was chosen by hand in the meantime: leave it.
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }

    private companion object {
        const val TAG = "M3Clock"
        const val ALARM_WAKE_UP = 1
        const val OTHER_WAKE_UP = 2
    }
}

fun AlarmManager.canBeExact() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()
