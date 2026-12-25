// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import kotlinx.serialization.Serializable

@Serializable
data class CountdownTimer(
    val id: Int = 0,
    val phase: Phase = Phase.Paused,
    /** What a full ring stands for: [initial], or more once minutes were added. */
    val total: Long = 0,
    /** The duration chosen at first. */
    val initial: Long = total,
    /** End of the countdown in epoch milliseconds, while running. */
    val endAt: Long = 0,
    /** Time left, while paused. */
    val left: Long = 0,
    val preset: TimerPreset? = null,
    /** Set while the end of the timer is ringing. */
    val ringingSince: Long? = null
) {
    enum class Phase { Running, Paused, Done }

    val isRunning get() = phase == Phase.Running
    val isDone get() = phase == Phase.Done

    /** Back to the duration chosen at first, and not started again. */
    val isReset get() = this == reset()

    fun leftAt(now: Long): Long = when (phase) {
        Phase.Running -> (endAt - now).coerceIn(0, total)
        Phase.Paused -> left
        Phase.Done -> 0
    }

    /** Pauses, resumes or restarts, depending on the phase. */
    fun toggle(now: Long): CountdownTimer = when (phase) {
        // Android can wake the app up a few seconds late: such a timer is over, not paused.
        Phase.Running if endAt <= now -> copy(phase = Phase.Done)

        Phase.Running -> copy(phase = Phase.Paused, left = leftAt(now), endAt = 0)

        Phase.Paused -> copy(phase = Phase.Running, endAt = now + left)

        Phase.Done -> reset().toggle(now)
    }

    fun reset() = copy(phase = Phase.Paused, total = initial, endAt = 0, left = initial, ringingSince = null)

    fun addMinute(now: Long): CountdownTimer {
        val newLeft = leftAt(now) + MINUTE
        return when (phase) {
            Phase.Running -> copy(endAt = now + newLeft, total = maxOf(total, newLeft))
            Phase.Paused -> copy(left = newLeft, total = maxOf(total, newLeft))
            Phase.Done -> copy(phase = Phase.Running, endAt = now + MINUTE, total = MINUTE, ringingSince = null)
        }
    }

    companion object {
        fun started(now: Long, duration: Long, preset: TimerPreset? = null, id: Int = 0) =
            CountdownTimer(id, total = duration, left = duration, preset = preset).toggle(now)
    }
}

enum class TimerPreset(val minutes: Int) { Tea(4), Pasta(9), Nap(20) }

/** Reads digits typed like on a microwave: "130" is 1 min 30 s. */
fun timerDigitsToMillis(digits: String): Long {
    val padded = digits.padStart(TIMER_DIGITS, '0')
    val (hours, minutes, seconds) = padded.chunked(2).map(String::toLong)
    return ((hours * 60 + minutes) * 60 + seconds) * 1000
}

const val TIMER_DIGITS = 6
