// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import kotlinx.serialization.Serializable

@Serializable
data class CountdownTimer(
    val phase: Phase = Phase.Idle,
    val total: Long = 0,
    /** End of the countdown in epoch milliseconds, while running. */
    val endAt: Long = 0,
    /** Time left, while paused. */
    val left: Long = 0,
    val preset: TimerPreset? = null,
    /** Set while the end of the timer is ringing. */
    val ringingSince: Long? = null
) {
    enum class Phase { Idle, Running, Paused, Done }

    fun leftAt(now: Long): Long = when (phase) {
        Phase.Running -> (endAt - now).coerceAtLeast(0)
        Phase.Paused -> left
        Phase.Idle, Phase.Done -> 0
    }

    fun start(now: Long, duration: Long = total, preset: TimerPreset? = this.preset) =
        CountdownTimer(Phase.Running, total = duration, endAt = now + duration, preset = preset)

    /** Pauses, resumes or restarts, depending on the phase. */
    fun toggle(now: Long): CountdownTimer = when (phase) {
        Phase.Idle -> this
        Phase.Running -> copy(phase = Phase.Paused, left = leftAt(now))
        Phase.Paused -> copy(phase = Phase.Running, endAt = now + left)
        Phase.Done -> start(now)
    }

    fun addMinute(now: Long): CountdownTimer {
        val newLeft = leftAt(now) + MINUTE
        return when (phase) {
            Phase.Idle -> this
            Phase.Running -> copy(endAt = now + newLeft, total = maxOf(total, newLeft))
            Phase.Paused -> copy(left = newLeft, total = maxOf(total, newLeft))
            Phase.Done -> start(now, MINUTE)
        }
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
