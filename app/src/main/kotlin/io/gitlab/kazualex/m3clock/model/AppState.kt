// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Also the color of the icon turned on in the manifest. */
val DEFAULT_COLOR = ThemeColor.Indigo

/** Everything the app remembers. Screens, notifications and system alarms are all derived from it. */
@Serializable
data class AppState(
    /** Sorted by time of day. The [reminders] are among them. */
    val alarms: List<Alarm> = emptyList(),
    val active: List<ActiveAlarm> = emptyList(),
    /** What a new alarm starts with. */
    val defaultAlert: Alert = Alert(),
    /** The [ids][City.id] of the cities of the world clock, in the chosen order. */
    val cities: List<String> = listOf("Montreal CA", "Dakar SN", "Tokyo JP", "Nouméa NC"),
    /** The last one added comes first. */
    val timers: List<CountdownTimer> = emptyList(),
    val stopwatch: Stopwatch = Stopwatch(),
    val bedtime: Bedtime = Bedtime(),
    /** When the bedtime mode going on ends. Null when it is off: the app then leaves Do Not Disturb alone. */
    val bedtimeModeUntil: Long? = null,
    /** The alarm that was skipped from its notification, which offers to undo it until the time of that ring. */
    val skipNotice: Int? = null,
    val look: Look = Look.System,
    val color: ThemeColor = DEFAULT_COLOR,
    /** Whether the app's icon has the main color too. */
    val matchIcon: Boolean = false,
    /** The last version whose changes were shown, or did not have to be. */
    val seenVersion: String? = null
) {
    val iconColor get() = if (matchIcon) color else DEFAULT_COLOR
    val ringingAlarm get() = active.firstOrNull { it.isRinging }

    /** The alarm that takes the whole screen: the one that rings, or else the one that waits for an answer. */
    val shownAlarm get() = ringingAlarm ?: active.firstOrNull { it.isAsking }
    val isRinging get() = ringingAlarm != null || timers.any { it.ringingSince != null }

    /** The next ones first. */
    val reminders get() = alarms.filter { it.isReminder }.sortedBy { it.date }

    /** The next alarm to ring, whether scheduled or snoozed, and when. */
    val nextAlarm: Pair<Long, Alarm>? get() {
        val scheduled = alarms.mapNotNull { alarm -> alarm.nextAt?.let { it to alarm } }
        val snoozed = active.mapNotNull { item -> item.snoozedUntil?.let { it to item.alarm } }
        return (scheduled + snoozed).minByOrNull { it.first }
    }
    val nextAlarmAt get() = nextAlarm?.first

    fun saveAlarm(alarm: Alarm, now: Long, zone: ZoneId): AppState {
        val id = if (alarm.id == Alarm.NEW_ID) newAlarmId() else alarm.id
        val saved = alarm.copy(id = id).withFreshPause(now, zone).turnedOn(now, zone)
        return copy(alarms = (alarms.filter { it.id != id } + saved).sortedBy { it.hour * 60 + it.minute })
    }

    /** A reminder that rings or is snoozed is no longer in the list, but keeps its number. */
    private fun newAlarmId() = ((alarms + active.map { it.alarm }).maxOfOrNull { it.id } ?: 0).coerceAtLeast(0) + 1

    fun deleteAlarm(id: Int) = copy(alarms = alarms.filter { it.id != id })

    fun setAlarmEnabled(id: Int, enabled: Boolean, now: Long, zone: ZoneId) = copy(
        alarms = alarms.map {
            when {
                it.id != id -> it
                enabled -> it.withPause(null).turnedOn(now, zone)
                else -> it.withPause(null).copy(enabled = false, nextAt = null)
            }
        }
    )

    /** Silences an alarm that repeats until this day. Without one, it is no longer paused. */
    fun pauseAlarm(id: Int, until: LocalDate?, now: Long, zone: ZoneId) = copy(
        alarms = alarms.map { if (it.id == id) it.withPause(until).turnedOn(now, zone) else it }
    )

    /** Silences the next ring of an alarm that repeats, and only that one. Another pause gives way to it. */
    fun skipAlarm(id: Int, now: Long, zone: ZoneId) = copy(
        alarms = alarms.map { if (it.id == id && it.canPause) it.skippingNext(now, zone).turnedOn(now, zone) else it }
    )

    /**
     * The next alarm, when it repeats and rings within [NOTICE_TIME]: its notification offers to skip this ring. Not
     * while another alarm is snoozed, which rings first.
     */
    fun upcomingAlarm(now: Long): Alarm? {
        val next = alarms.filter { it.nextAt != null }.minByOrNull { it.nextAt!! } ?: return null
        val isSoon = next.nextAt!! in now + 1..now + NOTICE_TIME
        return next.takeIf { it.canPause && isSoon && active.none { item -> item.snoozedUntil != null } }
    }

    /** The alarm of [skipNotice], as long as the ring it skips is still to come. */
    fun noticedSkip(now: Long, zone: ZoneId) = alarms.find { it.id == skipNotice && it.isSkippingAt(now, zone) }

    /** Does nothing for a notification that is out of date, as it would skip the ring after the one it was for. */
    fun skipFromNotice(id: Int, now: Long, zone: ZoneId) =
        if (upcomingAlarm(now)?.id == id) skipAlarm(id, now, zone).copy(skipNotice = id) else this

    fun undoNoticedSkip(now: Long, zone: ZoneId): AppState {
        val alarm = noticedSkip(now, zone) ?: return this
        return setAlarmEnabled(alarm.id, true, now, zone).copy(skipNotice = null)
    }

    /** A reminder of the past remains off. */
    private fun Alarm.turnedOn(now: Long, zone: ZoneId): Alarm {
        val next = nextAfter(now, zone)
        return copy(enabled = next != null, nextAt = next)
    }

    fun previewAlarm(alarm: Alarm, now: Long) = ring(alarm.copy(id = Alarm.PREVIEW_ID), now)

    fun snooze(id: Int, now: Long) = copy(
        active = active.map {
            if (it.alarm.id == id && it.canSnooze && (it.isRinging || it.canAnswer(now))) it.snoozed(now) else it
        }
    )

    /** Silences an alarm, and asks whether the user is awake. A reminder is over at once: it does not wake anyone. */
    fun stopRinging(id: Int, now: Long) = copy(
        active = active.mapNotNull {
            when {
                it.alarm.id != id || !it.isRinging -> it
                it.alarm.isReminder -> null
                else -> it.copy(askedUntil = now + ANSWER_LIMIT)
            }
        }
    )

    /** One answer is enough for all the alarms that wait for it. */
    fun confirmAwake(now: Long) = copy(active = active.filterNot { it.canAnswer(now) })

    fun dismiss(id: Int) = copy(active = active.filter { it.alarm.id != id })

    /** Adds a city at the end, unless it is already there. */
    fun addCity(id: String) = copy(cities = cities - id + id)

    fun removeCity(id: String) = copy(cities = cities - id)

    fun chooseCity(id: String, isChosen: Boolean) = if (isChosen) addCity(id) else removeCity(id)

    /** Puts back a city that was removed from [index]. */
    fun restoreCity(id: String, index: Int) =
        copy(cities = (cities - id).toMutableList().apply { add(index.coerceAtMost(size), id) })

    fun startTimer(now: Long, duration: Long, preset: TimerPreset? = null) =
        copy(timers = listOf(CountdownTimer.started(now, duration, preset, newTimerId())) + timers)

    fun changeTimer(id: Int, change: CountdownTimer.() -> CountdownTimer) =
        copy(timers = timers.map { if (it.id == id) it.change() else it })

    fun removeTimer(id: Int) = copy(timers = timers.filter { it.id != id })

    /** Puts back a timer that was removed from [index], but does not make it ring again. */
    fun restoreTimer(timer: CountdownTimer, index: Int): AppState {
        val id = if (timers.any { it.id == timer.id }) newTimerId() else timer.id
        val restored = timer.copy(id = id, ringingSince = null)
        return copy(timers = timers.toMutableList().apply { add(index.coerceIn(0, size), restored) })
    }

    private fun newTimerId() = (timers.maxOfOrNull { it.id } ?: 0) + 1

    fun withBedtime(bedtime: Bedtime, now: Long, zone: ZoneId) =
        copy(bedtime = bedtime.copy(remindAt = bedtime.nextReminder(now, zone)))

    /** Recomputes what depends on the wall clock, after the time or the time zone changed. */
    fun rescheduled(now: Long, zone: ZoneId) = copy(
        alarms = alarms.map {
            when {
                !it.enabled -> it

                // Even in the past, to ring late or to be reported as missed.
                it.date != null -> it.copy(nextAt = it.timeOn(it.date, zone))

                else -> it.withFreshPause(now, zone).run { copy(nextAt = nextAfter(now, zone)) }
            }
        }
    ).withBedtime(bedtime, now, zone)

    /**
     * After a restart, whatever was ringing has to ring again. It goes through the system alarm like
     * any other, because Android mutes sounds started by a boot receiver.
     */
    fun restarted(now: Long) = copy(
        active = active.map {
            val ringsAgain = it.isRinging || (it.isAsking && !it.canSnooze)
            if (ringsAgain) it.copy(snoozedUntil = now, askedUntil = null) else it
        }
    )

    internal fun ring(alarm: Alarm, now: Long) = copy(
        active =
            active.filter { it.alarm.id != alarm.id } + ActiveAlarm(alarm, now)
    )
}

enum class Look { Light, Dark, System }

enum class ThemeColor {
    Red,
    Pink,
    Purple,
    DeepPurple,
    Indigo,
    Blue,
    Cyan,
    Teal,
    Green,
    LightGreen,
    Amber,
    DeepOrange
}
