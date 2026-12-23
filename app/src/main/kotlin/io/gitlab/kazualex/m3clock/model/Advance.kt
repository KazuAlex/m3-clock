package io.gitlab.kazualex.m3clock.model

import java.time.ZoneId

/** How long an alarm or timer rings before giving up. */
const val RING_LIMIT = 10 * MINUTE

/** Past this delay, when the phone was off for example, an alarm is reported as missed instead of ringing. */
const val LATE_LIMIT = 30 * MINUTE

data class Advanced(val state: AppState, val missed: List<Alarm>, val isBedtimeSoon: Boolean)

/** Makes everything due at [now] happen. Calling it early or twice changes nothing. */
fun AppState.advance(now: Long, zone: ZoneId): Advanced {
    val missed = mutableListOf<Alarm>()

    val stillActive = active.mapNotNull { item ->
        when {
            item.isRinging && now - item.ringingSince < RING_LIMIT -> item

            item.isRinging && item.canSnooze && now - item.ringingSince < LATE_LIMIT -> item.snoozed(now)

            item.snoozedUntil != null && item.snoozedUntil > now -> item

            item.snoozedUntil != null && now - item.snoozedUntil < LATE_LIMIT ->
                item.copy(snoozedUntil = null, ringingSince = now)

            else -> {
                missed += item.alarm
                null
            }
        }
    }

    val due = alarms.filter { it.nextAt != null && it.nextAt <= now }
    val (late, onTime) = due.partition { now - it.nextAt!! >= LATE_LIMIT }
    missed += late

    val advancedAlarms = alarms.map {
        when {
            it !in due -> it
            it.days.isEmpty() -> it.copy(enabled = false, nextAt = null)
            else -> it.copy(nextAt = it.nextAfter(now, zone))
        }
    }

    val remindAt = bedtime.remindAt
    val isReminderDue = remindAt != null && remindAt <= now
    return Advanced(
        state = onTime.fold(copy(alarms = advancedAlarms, active = stillActive)) { state, alarm ->
            state.ring(alarm, now)
        }
            .copy(
                timer = timer.advance(now),
                bedtime = if (isReminderDue) bedtime.copy(remindAt = bedtime.nextReminder(now, zone)) else bedtime
            ),
        missed = missed.filter { !it.isPreview },
        isBedtimeSoon = isReminderDue && now - remindAt < LATE_LIMIT
    )
}

private fun CountdownTimer.advance(now: Long): CountdownTimer = when {
    phase == CountdownTimer.Phase.Running && endAt <= now ->
        copy(phase = CountdownTimer.Phase.Done, ringingSince = now.takeIf { now - endAt < LATE_LIMIT })

    ringingSince != null && now - ringingSince >= RING_LIMIT -> copy(ringingSince = null)

    else -> this
}

/** The next time [advance] has something to do, other than [AppState.nextAlarmAt]. */
fun AppState.nextOtherEventAt(now: Long, zone: ZoneId): Long? = listOfNotNull(
    active.filter { it.isRinging }.minOfOrNull { it.ringingSince + RING_LIMIT },
    timer.endAt.takeIf { timer.phase == CountdownTimer.Phase.Running },
    timer.ringingSince?.plus(RING_LIMIT),
    bedtime.remindAt,
    bedtime.nextDoNotDisturbChange(now, zone)
).minOrNull()
