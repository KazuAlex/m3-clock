// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.ZoneId

/** How long a timer rings before giving up. An alarm has its own [limit][Alert.stopAfterMinutes]. */
const val RING_LIMIT = 10 * MINUTE

/** How long before it rings an alarm that repeats shows a notification, to skip this ring from there. */
const val NOTICE_TIME = 120 * MINUTE

/** Past this delay, when the phone was off for example, an alarm is reported as missed instead of ringing. */
const val LATE_LIMIT = 30 * MINUTE

data class Advanced(val state: AppState, val missed: List<Alarm>, val isBedtimeSoon: Boolean)

/** Makes everything due at [now] happen. Calling it early or twice changes nothing. */
fun AppState.advance(now: Long, zone: ZoneId): Advanced {
    val missed = mutableListOf<Alarm>()

    val stillActive = active.mapNotNull { item ->
        when {
            item.isRinging && now < (item.missedAt ?: Long.MAX_VALUE) -> item

            item.snoozedUntil != null && item.snoozedUntil > now -> item

            item.snoozedUntil != null && now - item.snoozedUntil < LATE_LIMIT ->
                item.copy(snoozedUntil = null, ringingSince = now)

            // The start is checked too, in case the clock went back.
            item.askedUntil != null && now in item.askedUntil - ANSWER_LIMIT..<item.askedUntil -> item

            item.askedUntil != null && now - item.askedUntil < LATE_LIMIT ->
                if (item.canSnooze) item.snoozed(now) else item.copy(askedUntil = null, ringingSince = now)

            else -> {
                missed += item.alarm
                null
            }
        }
    }

    val due = alarms.filter { it.nextAt != null && it.nextAt <= now }
    val (late, onTime) = due.partition { now - it.nextAt!! >= LATE_LIMIT }
    missed += late

    val advancedAlarms = alarms.filterNot { it.isReminder && it in due }.map {
        when {
            it !in due -> it
            it.days.isEmpty() -> it.copy(enabled = false, nextAt = null)
            else -> it.withPause(null).run { copy(nextAt = nextAfter(now, zone)) }
        }
    }

    val remindAt = bedtime.remindAt
    val isReminderDue = remindAt != null && remindAt <= now
    return Advanced(
        state = onTime.fold(copy(alarms = advancedAlarms, active = stillActive)) { state, alarm ->
            state.ring(alarm, now)
        }
            .copy(
                timers = timers.map { it.advance(now) },
                skipNotice = skipNotice.takeIf { noticedSkip(now, zone) != null },
                bedtime = if (isReminderDue) bedtime.copy(remindAt = bedtime.nextReminder(now, zone)) else bedtime
            ),
        missed = missed.filter { !it.isPreview },
        isBedtimeSoon = isReminderDue && now - remindAt < LATE_LIMIT
    )
}

private fun CountdownTimer.advance(now: Long): CountdownTimer = when {
    isRunning && endAt <= now ->
        copy(phase = CountdownTimer.Phase.Done, ringingSince = now.takeIf { now - endAt < LATE_LIMIT })

    ringingSince != null && now - ringingSince >= RING_LIMIT -> copy(ringingSince = null)

    else -> this
}

/** The next time [advance] has something to do, other than [AppState.nextAlarmAt]. */
fun AppState.nextOtherEventAt(now: Long, zone: ZoneId): Long? = listOfNotNull(
    active.mapNotNull { it.missedAt ?: it.askedUntil }.minOrNull(),
    timers.filter { it.isRunning }.minOfOrNull { it.endAt },
    timers.mapNotNull { it.ringingSince }.minOrNull()?.plus(RING_LIMIT),
    bedtime.remindAt,
    bedtime.nextDoNotDisturbChange(now, zone),
    nextNoticeChange(now, zone)
).minOrNull()

/** When the notification of the alarm that rings soon appears, or when the one of a skipped ring goes away. */
private fun AppState.nextNoticeChange(now: Long, zone: ZoneId): Long? {
    val next = alarms.filter { it.canPause }.mapNotNull { it.nextAt }.minOrNull()
    return listOfNotNull(next?.minus(NOTICE_TIME)?.takeIf { it > now }, noticedSkip(now, zone)?.skippedAt).minOrNull()
}
