// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import kotlinx.serialization.Serializable

@Serializable
data class Stopwatch(
    /** Time counted before the last start. */
    val counted: Long = 0,
    val startedAt: Long? = null,
    /** Total time at the end of each lap. */
    val laps: List<Long> = emptyList()
) {
    val isRunning get() = startedAt != null

    fun elapsedAt(now: Long) = counted + if (startedAt == null) 0 else (now - startedAt).coerceAtLeast(0)

    fun toggle(now: Long) = if (isRunning) {
        copy(counted = elapsedAt(now), startedAt = null)
    } else {
        copy(startedAt = now)
    }

    fun lap(now: Long) = if (isRunning) copy(laps = laps + elapsedAt(now)) else this

    fun lapResults(): List<Lap> {
        val times = laps.mapIndexed { i, total -> total - (laps.getOrNull(i - 1) ?: 0) }
        val rank = times.size >= MIN_LAPS_TO_RANK
        return times.mapIndexed { i, time ->
            Lap(
                number = i + 1,
                time = time,
                total = laps[i],
                isFastest = rank && time == times.min(),
                isSlowest = rank && time != times.min() && time == times.max()
            )
        }
    }
}

private const val MIN_LAPS_TO_RANK = 3

data class Lap(val number: Int, val time: Long, val total: Long, val isFastest: Boolean, val isSlowest: Boolean)
