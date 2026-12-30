// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.content.Context
import android.text.format.DateFormat
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private const val MINUTE = 60_000L
private const val HOUR_MINUTES = 60
private const val DAY_MINUTES = 24 * HOUR_MINUTES

/** Past that, a date without its year could be mistaken for one of this year. */
private const val FAR_DAYS = 300

/** Digits, the same in every language. */
private fun twoDigits(value: Number) = value.toString().padStart(2, '0')

/** "06:45", from minutes after midnight. */
fun formatTime(minutes: Int) = "${twoDigits(minutes / HOUR_MINUTES)}:${twoDigits(minutes % HOUR_MINUTES)}"

val Alarm.time get() = formatTime(hour * HOUR_MINUTES + minute)

/** The phone's time at [millis]. */
fun clockTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).run { formatTime(hour * HOUR_MINUTES + minute) }

/** "Sunday, December 21", in the order of the language. */
fun longDate(now: Long, locale: Locale): String {
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    return format.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())).capitalized(locale)
}

/** "Mon, Jan 4", in the order of the language. With the year too when it is far from [today]. */
fun shortDate(day: LocalDate, today: LocalDate, locale: Locale) =
    shortDateInSentence(day, today, locale).capitalized(locale)

/** The same after other words: some languages write the days of the week without a capital. */
fun shortDateInSentence(day: LocalDate, today: LocalDate, locale: Locale): String {
    val skeleton = if (ChronoUnit.DAYS.between(today, day) > FAR_DAYS) "EEEdMMMy" else "EEEdMMM"
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    return format.format(day)
}

/** "Tomorrow", or "Mon, Jan 4". */
fun Context.dayText(day: LocalDate, today: LocalDate): String = when (day) {
    today -> getString(R.string.today)
    today.plusDays(1) -> getString(R.string.tomorrow)
    else -> shortDate(day, today, resources.configuration.locales[0])
}

/** "tomorrow", or "Mon, Jan 4" with what has to come before a date in the language, like "le" in French. */
fun Context.dayInSentence(day: LocalDate, today: LocalDate): String =
    closeDay(day, today) ?: getString(R.string.on_day, bareDate(day, today))

/** "tomorrow", or "Mon, Jan 4" alone: after a word that does without "le" in French, like "reprise". */
fun Context.dayAfterWord(day: LocalDate, today: LocalDate): String = closeDay(day, today) ?: bareDate(day, today)

/** "tomorrow", or "Mon": enough for a day of the coming week. */
fun Context.weekdayInSentence(day: LocalDate, today: LocalDate): String =
    closeDay(day, today) ?: day.dayOfWeek.getDisplayName(TextStyle.SHORT, resources.configuration.locales[0])

private fun Context.bareDate(day: LocalDate, today: LocalDate) =
    shortDateInSentence(day, today, resources.configuration.locales[0])

private fun Context.closeDay(day: LocalDate, today: LocalDate) = when (day) {
    today -> getString(R.string.today_in_sentence)
    today.plusDays(1) -> getString(R.string.tomorrow_in_sentence)
    else -> null
}

/** "8 h" or "7 h 30", from minutes. */
fun formatDuration(minutes: Int) =
    "${minutes / HOUR_MINUTES} h" + if (minutes % HOUR_MINUTES == 0) "" else " ${twoDigits(minutes % HOUR_MINUTES)}"

/** "06:12" or "1:06:12". The last second counts until it is over. */
fun formatCountdown(millis: Long): String {
    val seconds = (millis + 999) / 1000
    val hours = seconds / 3600
    return (if (hours > 0) "$hours:" else "") + "${twoDigits(seconds / 60 % 60)}:${twoDigits(seconds % 60)}"
}

/** "0:42", for less than an hour. The last second counts until it is over. */
fun formatShortCountdown(millis: Long): String {
    val seconds = (millis + 999) / 1000
    return "${seconds / 60}:${twoDigits(seconds % 60)}"
}

/** Minutes and seconds, then hundredths. */
fun stopwatchParts(millis: Long) =
    "${twoDigits(millis / MINUTE)}:${twoDigits(millis / 1000 % 60)}" to twoDigits(millis / 10 % 100)

fun formatLap(millis: Long, separator: Char): String {
    val (time, hundredths) = stopwatchParts(millis)
    return "$time$separator$hundredths"
}

/** "8 h 12 min", rounded up to the minute. */
fun Context.span(millis: Long): String {
    val minutes = ((millis + MINUTE - 1) / MINUTE).coerceAtLeast(1).toInt()
    val days = minutes / DAY_MINUTES
    val hours = minutes % DAY_MINUTES / HOUR_MINUTES
    return when {
        days > 0 -> resources.getQuantityString(R.plurals.duration_days, days, days, hours)
        hours > 0 -> getString(R.string.duration_hours, hours, minutes % HOUR_MINUTES)
        else -> getString(R.string.duration_minutes, minutes)
    }
}

/** What happens without an answer to "Are you awake?". */
fun Context.withoutAnswer(active: ActiveAlarm): String = if (active.canSnooze) {
    getString(
        R.string.no_answer_snooze,
        active.alarm.snooze.minutes
    )
} else {
    getString(R.string.no_answer_ring)
}

fun Context.nameOf(alarm: Alarm): String =
    alarm.label.ifBlank { getString(if (alarm.isReminder) R.string.reminder else R.string.tab_alarm) }

/** "5m timer", or "Pasta, 9m" when it comes from a preset. */
fun Context.nameOf(timer: CountdownTimer): String {
    val seconds = (timer.initial / 1000).toInt()
    val duration = listOf(
        R.string.timer_hours to seconds / 3600,
        R.string.timer_minutes to seconds / 60 % 60,
        R.string.timer_seconds to seconds % 60
    ).filter { (_, value) -> value > 0 }.joinToString(" ") { (unit, value) -> getString(unit, value) }
    val preset = timer.preset ?: return getString(R.string.timer_of, duration)
    return getString(R.string.timer_preset, getString(preset.nameRes), duration)
}

fun Context.repeatText(days: Set<DayOfWeek>, locale: Locale): String {
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    return when (days) {
        emptySet<DayOfWeek>() -> getString(R.string.repeat_once)
        DayOfWeek.entries.toSet() -> getString(R.string.repeat_every_day)
        DayOfWeek.entries.toSet() - weekend -> getString(R.string.repeat_weekdays)
        weekend -> getString(R.string.repeat_weekends)
        else -> days.sorted().joinToString { it.shortName(locale) }
    }
}

/** "Mon", or "Mo" in German. */
private fun DayOfWeek.shortName(locale: Locale) =
    getDisplayName(TextStyle.SHORT_STANDALONE, locale).take(3).removeSuffix(".").capitalized(locale)

fun DayOfWeek.fullName(locale: Locale) = getDisplayName(TextStyle.FULL_STANDALONE, locale).capitalized(locale)

fun String.capitalized(locale: Locale) = replaceFirstChar { it.titlecase(locale) }

fun City.isDaytimeAt(millis: Long) = timeAt(millis).hour in 7..18

/** "+13 h" or "+4 h 30": how far this zone is ahead of or behind [local]. */
fun Context.offsetText(zone: ZoneId, now: Long, local: ZoneId = ZoneId.systemDefault()): String {
    val instant = Instant.ofEpochMilli(now)
    val minutes = (zone.rules.getOffset(instant).totalSeconds - local.rules.getOffset(instant).totalSeconds) / 60
    return if (minutes == 0) getString(R.string.same_time) else signedDuration(minutes)
}

/** "+13 h, tomorrow". */
fun Context.offsetAndDayText(zone: ZoneId, now: Long, local: ZoneId = ZoneId.systemDefault()): String {
    val offset = offsetText(zone, now, local)
    val instant = Instant.ofEpochMilli(now)
    val there = instant.atZone(zone).toLocalDate()
    val here = instant.atZone(local).toLocalDate()
    return when {
        there > here -> getString(R.string.offset_tomorrow, offset)
        there < here -> getString(R.string.offset_yesterday, offset)
        else -> offset
    }
}

private fun signedDuration(minutes: Int) = (if (minutes > 0) "+" else "−") + formatDuration(abs(minutes))

/** "UTC+3" or "UTC−4:30", from minutes ahead of UTC. */
fun formatUtcOffset(minutes: Int): String {
    val sign = if (minutes < 0) "−" else "+"
    val rest = abs(minutes) % HOUR_MINUTES
    return "UTC$sign${abs(minutes) / HOUR_MINUTES}" + if (rest == 0) "" else ":${twoDigits(rest)}"
}
