// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.gitlab.kazualex.m3clock.AlarmActivity
import io.gitlab.kazualex.m3clock.MainActivity
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Bedtime
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.dayInSentence
import io.gitlab.kazualex.m3clock.ui.formatCountdown
import io.gitlab.kazualex.m3clock.ui.formatDuration
import io.gitlab.kazualex.m3clock.ui.formatTime
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.span
import io.gitlab.kazualex.m3clock.ui.theme.lightScheme
import io.gitlab.kazualex.m3clock.ui.time
import io.gitlab.kazualex.m3clock.ui.withoutAnswer
import java.time.ZoneId

class ClockNotifications(private val app: Context) {
    private val manager = NotificationManagerCompat.from(app)

    /** Follows the language chosen in the app, which services and receivers ignore before Android 13. */
    private val context get() = ContextCompat.getContextForLanguage(app)

    /** Shows what [state] calls for and removes the rest. The alarm is left to [RingService]. */
    fun show(state: AppState, now: Long, zone: ZoneId = ZoneId.systemDefault()) {
        showTimers(state, now)
        val skipped = state.noticedSkip(now, zone)?.let { skippedAlarm(state, it, now, zone) }
        showOrCancel(UPCOMING, skipped ?: state.upcomingAlarm(now)?.let { upcomingAlarm(state, it, now) })
        showOrCancel(STOPWATCH, stopwatch(state, now))
        showOrCancel(BEDTIME_ON, state.bedtimeModeUntil?.let { bedtimeOn(state, it) })
        val isNightSettled = state.bedtimeModeUntil != null || (state.bedtime.skippedUntil ?: 0) > now
        if (isNightSettled) manager.cancel(BEDTIME_SOON)
        if (state.ringingAlarm == null) manager.cancel(ALARM)
        val asking = state.shownAlarm?.takeIf { it.isAsking }
        showOrCancel(AWAKE, asking?.let { awake(state, it) })
    }

    fun showTimers(state: AppState, now: Long) {
        val wanted = state.timers.mapNotNull { timer(state, it, now) }.toMap()
        // Those of the timers removed or reset in the meantime.
        manager.activeNotifications.map { it.id }.filter { it >= FIRST_TIMER && it !in wanted }.forEach(manager::cancel)
        wanted.forEach(::post)
    }

    /** The notification that keeps [RingService] running. */
    fun foreground(state: AppState, now: Long, isAlarmSeen: Boolean = false): Pair<Int, Notification>? {
        val alarm = state.ringingAlarm
        if (alarm != null) return (if (isAlarmSeen) SEEN_ALARM else ALARM) to alarm(state, alarm, now, isAlarmSeen)
        // The oldest one, so that adding a timer does not change it.
        val timer = state.timers.run {
            findLast { it.ringingSince != null } ?: findLast { it.isRunning }
        }
        return timer?.let { timer(state, it, now) }
    }

    fun placeholder(): Pair<Int, Notification> = PLACEHOLDER to
        builder(ONGOING_CHANNEL, AppState()).setContentTitle(context.getString(R.string.app_name)).build()

    private fun alarm(state: AppState, active: ActiveAlarm, now: Long, isSeen: Boolean): Notification {
        val id = active.alarm.id
        val open = AlarmActivity.pendingIntent(app)
        // Once on the screen, the alarm must not be covered by its own notification.
        val builder = builder(if (isSeen) ONGOING_CHANNEL else RINGING_CHANNEL, state)
            .setSmallIcon(R.drawable.ic_alarm_filled)
            .setContentTitle(context.nameOf(active.alarm))
            .setContentText(clockTime(now))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(open)
        if (!isSeen) builder.setFullScreenIntent(open, true)
        if (active.canSnooze) {
            builder.addAction(0, context.getString(R.string.snooze), ClockAction.SnoozeAlarm.pendingIntent(app, id))
        }
        val stop = when (active.alarm.challenge.type) {
            ChallengeType.None -> R.string.dismiss to ClockAction.DismissAlarm.pendingIntent(app, id)
            ChallengeType.Math -> R.string.solve_to_dismiss to open
            ChallengeType.Qr -> R.string.scan_to_dismiss to open
        }
        return builder.addAction(0, context.getString(stop.first), stop.second).build()
    }

    /** Before an alarm that repeats, to skip this ring. It counts down by itself, without waking the phone up. */
    private fun upcomingAlarm(state: AppState, alarm: Alarm, now: Long): Notification {
        val left = (alarm.nextAt ?: now) - now
        val title = context.nameOf(alarm)
        val views = RemoteViews(app.packageName, R.layout.notification_count).apply {
            setTextViewText(R.id.title, title)
            setViewVisibility(R.id.text, View.GONE)
            setViewVisibility(R.id.text_count, View.VISIBLE)
            val end = SystemClock.elapsedRealtime() + left
            setChronometer(R.id.text_count, end, context.getString(R.string.rings_in), true)
            setChronometerCountDown(R.id.text_count, true)
            setViewVisibility(R.id.chronometer, View.GONE)
            setViewVisibility(R.id.time, View.VISIBLE)
            setTextViewText(R.id.time, alarm.time)
        }
        return upcoming(state)
            .setContentTitle(title)
            // Where the phone does not show the count.
            .setContentText(context.getString(R.string.rings_in, context.span(left)))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .addAction(
                0,
                context.getString(R.string.skip_this_time),
                ClockAction.SkipAlarm.pendingIntent(app, alarm.id)
            )
            .build()
    }

    /** In place of the one before, once its ring is skipped from there. */
    private fun skippedAlarm(state: AppState, alarm: Alarm, now: Long, zone: ZoneId): Notification {
        val back = context.dayInSentence(dayAt(alarm.nextAt ?: now, zone), dayAt(now, zone))
        return upcoming(state)
            .setSmallIcon(R.drawable.ic_skip_next)
            .setContentTitle(context.getString(R.string.alarm_skipped, context.nameOf(alarm)))
            .setContentText(context.getString(R.string.rings_again_day, back))
            .addAction(0, context.getString(R.string.undo), ClockAction.UndoSkip.pendingIntent(app, alarm.id))
            .build()
    }

    private fun upcoming(state: AppState) = builder(UPCOMING_CHANNEL, state)
        .setSubText(context.getString(R.string.upcoming_alarm))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(MainActivity.pendingIntent(app, Tab.Alarm))

    /** "Are you awake?" It only opens or floats when the alarm was stopped from its notification. */
    private fun awake(state: AppState, active: ActiveAlarm): Notification {
        val isSeen = active.ringingSince == RingService.seenAlarm.value
        val open = AlarmActivity.pendingIntent(app)
        val builder = builder(if (isSeen) ONGOING_CHANNEL else RINGING_CHANNEL, state)
            .setContentTitle(context.getString(R.string.are_you_awake))
            .setContentText(context.withoutAnswer(active))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.i_am_up), ClockAction.ConfirmAwake.pendingIntent(app))
        if (!isSeen) builder.setFullScreenIntent(open, true)
        if (active.canSnooze) {
            val snooze = ClockAction.SnoozeAlarm.pendingIntent(app, active.alarm.id)
            builder.addAction(0, context.getString(R.string.snooze), snooze)
        }
        return builder.build()
    }

    /** The notification of a timer and its number, unless it has nothing to say. */
    private fun timer(state: AppState, timer: CountdownTimer, now: Long): Pair<Int, Notification>? = when {
        timer.ringingSince != null -> FIRST_TIMER_DONE + timer.id to timerDone(state, timer)
        timer.isDone || timer.isReset -> null
        else -> FIRST_TIMER + timer.id to timerGoingOn(state, timer, now)
    }

    private fun timerGoingOn(state: AppState, timer: CountdownTimer, now: Long): Notification {
        val left = timer.leftAt(now)
        val title = context.nameOf(timer)
        val text = if (timer.isRunning) {
            context.getString(
                R.string.ends_at,
                clockTime(timer.endAt)
            )
        } else {
            context.getString(R.string.paused)
        }
        val toggle = if (timer.isRunning) R.string.pause else R.string.resume
        return ongoing(
            state,
            Tab.Timer,
            title,
            text,
            Count(left, timer.isRunning, isDown = true, progress = left.toFloat() / timer.total)
        )
            .addAction(0, context.getString(toggle), ClockAction.ToggleTimer.pendingIntent(app, timer.id))
            .addAction(
                0,
                context.getString(R.string.add_one_min),
                ClockAction.AddTimerMinute.pendingIntent(app, timer.id)
            )
            .addAction(0, context.getString(R.string.reset), ClockAction.ResetTimer.pendingIntent(app, timer.id))
            .build()
    }

    private fun timerDone(state: AppState, timer: CountdownTimer) = builder(RINGING_CHANNEL, state)
        .setSmallIcon(R.drawable.ic_alarm_filled)
        .setSubText(context.getString(Tab.Timer.title))
        .setContentTitle(context.getString(R.string.time_is_up))
        .setContentText(context.nameOf(timer))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setOngoing(true)
        .setContentIntent(MainActivity.pendingIntent(app, Tab.Timer))
        .addAction(0, context.getString(R.string.stop), ClockAction.ResetTimer.pendingIntent(app, timer.id))
        .addAction(0, context.getString(R.string.add_one_min), ClockAction.AddTimerMinute.pendingIntent(app, timer.id))
        .build()

    private fun stopwatch(state: AppState, now: Long): Notification? {
        val stopwatch = state.stopwatch
        if (stopwatch == Stopwatch()) return null
        val elapsed = stopwatch.elapsedAt(now)
        val title = context.getString(R.string.lap_number, stopwatch.laps.size + 1)
        val text = context.getString(if (stopwatch.isRunning) R.string.running else R.string.paused)
        val builder = ongoing(state, Tab.Stopwatch, title, text, Count(elapsed, stopwatch.isRunning, isDown = false))
        return if (stopwatch.isRunning) {
            builder
                .addAction(0, context.getString(R.string.pause), ClockAction.ToggleStopwatch.pendingIntent(app))
                .addAction(0, context.getString(R.string.lap), ClockAction.AddLap.pendingIntent(app))
        } else {
            builder
                .addAction(0, context.getString(R.string.resume), ClockAction.ToggleStopwatch.pendingIntent(app))
                .addAction(0, context.getString(R.string.reset), ClockAction.ResetStopwatch.pendingIntent(app))
        }.build()
    }

    fun showBedtimeSoon(bedtime: Bedtime) {
        val text = context.getString(
            R.string.bedtime_soon_text,
            formatDuration(bedtime.duration),
            formatTime(bedtime.wake)
        )
        val builder = bedtime(AppState())
            .setContentTitle(context.getString(R.string.bedtime_soon))
            .setContentText(text)
            .setTimeoutAfter(Bedtime.REMINDER_MINUTES * 60_000L)
            .setAutoCancel(true)
        if (bedtime.doNotDisturb) {
            builder
                .addAction(
                    0,
                    context.getString(R.string.bedtime_start_now),
                    ClockAction.StartBedtime.pendingIntent(app)
                )
                .addAction(0, context.getString(R.string.bedtime_skip), ClockAction.SkipBedtime.pendingIntent(app))
        }
        post(BEDTIME_SOON, builder.build())
    }

    private fun bedtimeOn(state: AppState, end: Long) = bedtime(state)
        .setContentTitle(context.getString(R.string.bedtime_on))
        .setContentText(context.getString(R.string.bedtime_on_text, clockTime(end)))
        .setOngoing(true)
        .setSilent(true)
        .addAction(0, context.getString(R.string.turn_off), ClockAction.SkipBedtime.pendingIntent(app))
        .build()

    private fun bedtime(state: AppState) = builder(REMINDERS_CHANNEL, state)
        .setSmallIcon(R.drawable.ic_bedtime_filled)
        .setSubText(context.getString(Tab.Bedtime.title))
        .setContentIntent(MainActivity.pendingIntent(app, Tab.Bedtime))

    fun showMissed(alarm: Alarm) {
        val text = context.getString(
            R.string.alarm_and_time,
            context.nameOf(alarm),
            formatTime(alarm.hour * 60 + alarm.minute)
        )
        val notification = builder(REMINDERS_CHANNEL, AppState())
            .setSmallIcon(R.drawable.ic_alarm_filled)
            .setContentTitle(
                context.getString(if (alarm.isReminder) R.string.missed_reminder else R.string.missed_alarm)
            )
            .setContentText(text)
            .setContentIntent(MainActivity.pendingIntent(app, Tab.Alarm))
            .setAutoCancel(true)
            .build()
        post(FIRST_MISSED + alarm.id, notification)
    }

    private class Count(val millis: Long, val isRunning: Boolean, val isDown: Boolean, val progress: Float? = null)

    /** A notification with the time in large digits, which Android keeps up to date by itself. */
    private fun ongoing(
        state: AppState,
        tab: Tab,
        title: String,
        text: String,
        count: Count
    ): NotificationCompat.Builder {
        fun views(withProgress: Boolean) = RemoteViews(app.packageName, R.layout.notification_count).apply {
            setTextViewText(R.id.title, title)
            setTextViewText(R.id.text, text)
            setViewVisibility(R.id.chronometer, if (count.isRunning) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.time, if (count.isRunning) View.GONE else View.VISIBLE)
            if (count.isRunning) {
                val offset = if (count.isDown) count.millis else -count.millis
                setChronometer(R.id.chronometer, SystemClock.elapsedRealtime() + offset, null, true)
                setChronometerCountDown(R.id.chronometer, count.isDown)
            } else {
                setTextViewText(
                    R.id.time,
                    formatCountdown(
                        if (count.isDown) {
                            count.millis
                        } else {
                            count.millis / 1000 *
                                1000
                        }
                    )
                )
            }
            if (withProgress && count.progress != null) {
                setViewVisibility(R.id.progress, View.VISIBLE)
                setProgressBar(R.id.progress, PROGRESS_MAX, (count.progress * PROGRESS_MAX).toInt(), false)
            }
        }
        return builder(ONGOING_CHANNEL, state)
            .setSmallIcon(tab.selectedIcon)
            .setSubText(context.getString(tab.title))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views(withProgress = false))
            .setCustomBigContentView(views(withProgress = true))
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setOngoing(true)
            .setContentIntent(MainActivity.pendingIntent(app, tab))
    }

    private fun builder(channel: String, state: AppState): NotificationCompat.Builder {
        createChannels()
        return NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_alarm_filled)
            .setColor(state.color.lightScheme.primary.toArgb())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
    }

    /** Creating a channel again only updates its name, for when the language changed. */
    private fun createChannels() {
        fun channel(id: String, importance: Int, name: Int) =
            NotificationChannelCompat.Builder(id, importance).setName(context.getString(name))
        manager.createNotificationChannelsCompat(
            listOf(
                // No sound: RingPlayer plays it, so that it loops and stops with the alarm.
                channel(RINGING_CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH, R.string.channel_ringing)
                    .setSound(null, null)
                    .setVibrationEnabled(false)
                    .build(),
                // No sound either, but not "low": Android can hide those from the lock screen.
                channel(ONGOING_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_ongoing)
                    .setSound(null, null)
                    .build(),
                channel(REMINDERS_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_reminders)
                    .build(),
                // Early in the morning for most alarms: it must not wake anyone up.
                channel(UPCOMING_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_upcoming)
                    .setSound(null, null)
                    .setVibrationEnabled(false)
                    .build()
            )
        )
    }

    private fun showOrCancel(id: Int, notification: Notification?) =
        if (notification == null) manager.cancel(id) else post(id, notification)

    private fun post(id: Int, notification: Notification) {
        val isAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (isAllowed) manager.notify(id, notification)
    }

    companion object {
        const val RINGING_CHANNEL = "ringing"
        private const val ONGOING_CHANNEL = "ongoing"
        private const val REMINDERS_CHANNEL = "reminders"
        private const val UPCOMING_CHANNEL = "upcoming"

        private const val PLACEHOLDER = 1
        private const val ALARM = 2

        // Another number, as Android keeps a floating notification on the screen when it only changes.
        private const val SEEN_ALARM = 20
        private const val AWAKE = 21
        private const val STOPWATCH = 5
        private const val BEDTIME_SOON = 6
        private const val BEDTIME_ON = 7
        private const val UPCOMING = 8
        private const val FIRST_MISSED = 100

        // Each timer has its own numbers, above all the others.
        private const val FIRST_TIMER = 1_000_000
        private const val FIRST_TIMER_DONE = 2_000_000

        private const val PROGRESS_MAX = 1000
    }
}
