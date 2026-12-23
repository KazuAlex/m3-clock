// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Times are in minutes after midnight. */
@Serializable
data class Bedtime(
    val bed: Int = 22 * 60 + 45,
    val wake: Int = 6 * 60 + 45,
    val nights: Set<DayOfWeek> = DayOfWeek.entries.toSet() - DayOfWeek.FRIDAY - DayOfWeek.SATURDAY,
    val reminder: Boolean = false,
    val doNotDisturb: Boolean = false,
    /** Next bedtime reminder, in epoch milliseconds. */
    val remindAt: Long? = null,
    /** End of the night that was started by hand, before its time. */
    val startedUntil: Long? = null,
    /** End of the night that was skipped or turned off. */
    val skippedUntil: Long? = null
) {
    val duration get() = Math.floorMod(wake - bed, DAY_MINUTES)

    /** When the bedtime mode going on at [now] ends. Null when it is off. */
    fun activeUntil(now: Long, zone: ZoneId): Long? {
        if (!doNotDisturb) return null
        if (startedUntil != null && now < startedUntil) return startedUntil
        val end = nightsAround(now, zone).firstOrNull { now in it }?.let { it.last + 1 } ?: return null
        return end.takeIf { skippedUntil == null || end > skippedUntil }
    }

    fun startNow(now: Long, zone: ZoneId) = copy(startedUntil = endOfNight(now, zone), skippedUntil = null)

    fun skipTonight(now: Long, zone: ZoneId) = copy(startedUntil = null, skippedUntil = endOfNight(now, zone))

    /** The end of the current night or, during the day, of the next one. */
    private fun endOfNight(now: Long, zone: ZoneId) =
        nightsAround(now, zone).map { it.last + 1 }.firstOrNull { it > now }

    /** The next time Do Not Disturb has to turn on or off. */
    fun nextDoNotDisturbChange(now: Long, zone: ZoneId): Long? = if (doNotDisturb) {
        (nightsAround(now, zone).flatMap { listOf(it.first, it.last + 1) } + listOfNotNull(startedUntil))
            .filter { it > now }
            .minOrNull()
    } else {
        null
    }

    fun nextReminder(now: Long, zone: ZoneId): Long? = if (reminder) {
        nightsAround(now, zone).map { it.first - REMINDER_MINUTES * MINUTE }.firstOrNull { it > now }
    } else {
        null
    }

    /** The nights from the current one to the same one next week, in order. */
    private fun nightsAround(now: Long, zone: ZoneId): List<LongRange> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return (-2L..8L).map(today::plusDays).filter { it.dayOfWeek in nights }.map { evening ->
            // A bedtime before noon belongs to the evening of the day before: Monday night at 00:30.
            val day = if (bed < DAY_MINUTES / 2) evening.plusDays(1) else evening
            val start = day.atStartOfDay().plusMinutes(bed.toLong())
            val end = start.plusMinutes(duration.toLong())
            start.atZone(zone).toInstant().toEpochMilli() until end.atZone(zone).toInstant().toEpochMilli()
        }
    }

    companion object {
        const val DAY_MINUTES = 24 * 60
        const val REMINDER_MINUTES = 30
        const val STEP_MINUTES = 15
    }
}
