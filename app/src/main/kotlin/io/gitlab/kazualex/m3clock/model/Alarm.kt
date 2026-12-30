// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.Serializable

@Serializable
data class Alarm(
    val id: Int = NEW_ID,
    val hour: Int = 7,
    val minute: Int = 0,
    val label: String = "",
    /** Empty for an alarm that rings once. */
    val days: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    val challenge: Challenge = Challenge(),
    val snooze: Snooze = Snooze(),
    val alert: Alert = Alert(),
    /** The first day it can ring again, for an alarm that repeats. */
    @Serializable(with = DaySerializer::class)
    val pausedUntil: LocalDate? = null,
    /** When the only ring that the pause is for would have been, if it skips one. In epoch milliseconds. */
    val skippedAt: Long? = null,
    /** The only day it rings, for a reminder. */
    @Serializable(with = DaySerializer::class)
    val date: LocalDate? = null,
    /** When it rings next, in epoch milliseconds. Null when it is off. */
    val nextAt: Long? = null
) {
    val isPreview get() = id == PREVIEW_ID

    /** Rings on its [date], then disappears. */
    val isReminder get() = date != null

    /** An alarm that rings once is turned off instead. */
    val canPause get() = days.isNotEmpty()

    /** Until the day it can ring again. A pause that skips one ring is already over at the time of that ring. */
    fun isPausedAt(now: Long, zone: ZoneId) = canPause && pausedUntil != null && dayAt(now, zone) < pausedUntil &&
        (skippedAt == null || skippedAt > now)

    /** Paused for its next ring only. */
    fun isSkippingAt(now: Long, zone: ZoneId) = skippedAt != null && isPausedAt(now, zone)

    /** Without a day, it is no longer paused. */
    fun withPause(until: LocalDate?) = copy(pausedUntil = until, skippedAt = null)

    /** Does not ring the next time. Another pause gives way to this one. */
    fun skippingNext(now: Long, zone: ZoneId): Alarm {
        val next = withPause(null).nextAfter(now, zone)
        if (!canPause || next == null) return this
        return copy(pausedUntil = dayAt(next, zone).plusDays(1), skippedAt = next)
    }

    /**
     * Forgets a pause that is over, and moves a skip to what is now the next ring: the time, the days or the time
     * zone may have changed since it was chosen.
     */
    fun withFreshPause(now: Long, zone: ZoneId) = when {
        !isPausedAt(now, zone) -> withPause(null)
        skippedAt != null -> skippingNext(now, zone)
        else -> this
    }

    /** The first time this alarm rings strictly after [now]. Null for a reminder of the past. */
    fun nextAfter(now: Long, zone: ZoneId): Long? {
        if (date != null) return timeOn(date, zone).takeIf { it > now }
        val today = dayAt(now, zone)
        val first = maxOf(today, pausedUntil ?: today)
        return (0L..7L)
            .map(first::plusDays)
            .filter { days.isEmpty() || it.dayOfWeek in days }
            .map { timeOn(it, zone) }
            .first { it > now }
    }

    internal fun timeOn(day: LocalDate, zone: ZoneId) =
        day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    /** The first day a pause can cover: tomorrow, once it has rung today. */
    fun pauseStart(now: Long, zone: ZoneId): LocalDate {
        val today = dayAt(now, zone)
        return if (timeOn(today, zone) > now) today else today.plusDays(1)
    }

    /** How many times it does not ring when it is paused from [start], until it can ring again on [end]. */
    fun skippedBetween(start: LocalDate, end: LocalDate) =
        generateSequence(start) { it.plusDays(1) }.takeWhile { it < end }.count { it.dayOfWeek in days }

    companion object {
        const val NEW_ID = 0
        const val PREVIEW_ID = -1

        /** What a new reminder starts with: tomorrow morning. */
        fun newReminder(today: LocalDate, alert: Alert) = Alarm(hour = 9, date = today.plusDays(1), alert = alert)

        /** The longest pause, in days. */
        const val MAX_PAUSE = 365L
    }
}

@Serializable
data class Challenge(
    val type: ChallengeType = ChallengeType.None,
    val level: MathLevel = MathLevel.Medium,
    val sums: Int = 3,
    /** Content of the QR code that dismisses the alarm. */
    val qrCode: String? = null
) {
    val isReady get() = type != ChallengeType.Qr || qrCode != null

    companion object {
        val SUMS_RANGE = 1..10
    }
}

enum class ChallengeType { None, Math, Qr }

enum class MathLevel { Easy, Medium, Hard }

@Serializable
data class Snooze(
    val enabled: Boolean = true,
    val minutes: Int = 10,
    /** Null when there is no limit. */
    val maxTimes: Int? = 3
) {
    companion object {
        val MINUTES = listOf(5, 10, 15, 20, 30)
        val MAX_TIMES = listOf(1, 2, 3, 5, null)
    }
}

/**
 * An alarm that went off and is not over yet. It rings, then the app asks "Are you awake?". Until the answer is yes,
 * it can be snoozed and ring again.
 */
@Serializable
data class ActiveAlarm(
    /** The alarm as it was when it went off, so that editing it does not change the challenge. */
    val alarm: Alarm,
    val ringingSince: Long,
    val snoozedUntil: Long? = null,
    val snoozesLeft: Int? = alarm.snooze.maxTimes,
    /** How long the app waits for the answer. */
    val askedUntil: Long? = null
) {
    val isRinging get() = snoozedUntil == null && askedUntil == null
    val isAsking get() = askedUntil != null

    /** When it gives up. Null when it rings until it is dismissed. */
    val missedAt get() = if (isRinging) alarm.alert.stopAfterMinutes?.let { ringingSince + it * MINUTE } else null
    val canSnooze get() = alarm.snooze.enabled && (snoozesLeft == null || snoozesLeft > 0)

    fun snoozed(now: Long) = copy(
        snoozedUntil = now + alarm.snooze.minutes * MINUTE,
        snoozesLeft = snoozesLeft?.minus(1),
        askedUntil = null
    )

    /** False right after the question appears, so that a double tap on the previous button does not answer it. */
    fun canAnswer(now: Long) = askedUntil != null && now - (askedUntil - ANSWER_LIMIT) !in 0..<DOUBLE_TAP
}

internal const val MINUTE = 60_000L

/** Without an answer to "Are you awake?" after that, the alarm goes on. */
internal const val ANSWER_LIMIT = MINUTE
private const val DOUBLE_TAP = 700L
