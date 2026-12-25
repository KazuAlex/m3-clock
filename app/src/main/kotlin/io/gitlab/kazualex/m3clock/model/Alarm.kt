// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.DayOfWeek
import java.time.Instant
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
    /** When it rings next, in epoch milliseconds. Null when it is off. */
    val nextAt: Long? = null
) {
    val isPreview get() = id == PREVIEW_ID

    /** The first time this alarm rings strictly after [now]. */
    fun nextAfter(now: Long, zone: ZoneId): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return (0L..7L)
            .map(today::plusDays)
            .filter { days.isEmpty() || it.dayOfWeek in days }
            .map { it.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli() }
            .first { it > now }
    }

    companion object {
        const val NEW_ID = 0
        const val PREVIEW_ID = -1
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
