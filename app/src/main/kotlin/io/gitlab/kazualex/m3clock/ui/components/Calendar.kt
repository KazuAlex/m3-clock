// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.capitalized
import io.gitlab.kazualex.m3clock.ui.fullName
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WEEK = 7

/**
 * One month at a time, to pick a day in [allowed]. The days from [bandStart] to the one before [picked] are
 * highlighted.
 */
@Composable
fun CalendarCard(
    picked: LocalDate,
    onPick: (LocalDate) -> Unit,
    today: LocalDate,
    allowed: ClosedRange<LocalDate>,
    modifier: Modifier = Modifier,
    bandStart: LocalDate? = null,
    hint: String? = null
) {
    // Goes to the month of each day that is picked.
    var month by rememberSaveable(picked) { mutableStateOf(YearMonth.from(picked)) }
    val locale = LocalConfiguration.current.locales[0]
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(8.dp)) {
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(monthName(month, locale), style = MaterialTheme.typography.titleMedium)
                    if (hint != null) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val first = YearMonth.from(minOf(today, allowed.start))
                IconButton(onClick = { month = month.minusMonths(1) }, enabled = month > first) {
                    Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_month))
                }
                val last = YearMonth.from(allowed.endInclusive)
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < last) {
                    Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_month))
                }
            }
            // The calendar says the whole date of each day.
            Row(Modifier.clearAndSetSemantics {}) {
                DayOfWeek.entries.forEach {
                    Text(
                        text = it.fullName(locale).take(1),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                    )
                }
            }
            val description = DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(locale, "EEEEdMMMMy"),
                locale
            )
            Column(Modifier.selectableGroup()) {
                month.weeks().forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            DayCell(
                                day = day,
                                description = day?.let(description::format).orEmpty(),
                                isPicked = day == picked,
                                isToday = day == today,
                                isEnabled = day != null && day in allowed,
                                band = bandStart?.let { bandShape(day, it, picked.minusDays(1)) },
                                onPick = onPick
                            )
                        }
                    }
                }
            }
        }
    }
}

/** From Monday to Sunday, with nothing for the days of the months before and after. */
private fun YearMonth.weeks(): List<List<LocalDate?>> {
    val before = List(atDay(1).dayOfWeek.ordinal) { null }
    val days = before + (1..lengthOfMonth()).map(::atDay)
    return days.chunked(WEEK) { week -> List(WEEK, week::getOrNull) }
}

private fun monthName(month: YearMonth, locale: Locale) =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yLLLL"), locale)
        .format(month).capitalized(locale)

/** Round at both ends of the band, of a week and of a month. Null outside of the band. */
private fun bandShape(day: LocalDate?, start: LocalDate, end: LocalDate): RoundedCornerShape? {
    if (day == null || day !in start..end) return null
    val isFirst = day == start || day.dayOfWeek == DayOfWeek.MONDAY || day.dayOfMonth == 1
    val isLast = day == end || day.dayOfWeek == DayOfWeek.SUNDAY || day.dayOfMonth == day.lengthOfMonth()
    val left = if (isFirst) 20.dp else 0.dp
    val right = if (isLast) 20.dp else 0.dp
    return RoundedCornerShape(topStart = left, bottomStart = left, topEnd = right, bottomEnd = right)
}

@Composable
private fun RowScope.DayCell(
    day: LocalDate?,
    description: String,
    isPicked: Boolean,
    isToday: Boolean,
    isEnabled: Boolean,
    band: RoundedCornerShape?,
    onPick: (LocalDate) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
        if (band != null) Box(Modifier.fillMaxWidth().height(40.dp).background(colors.secondaryContainer, band))
        if (day == null) return@Box
        Surface(
            shape = CircleShape,
            color = if (isPicked) colors.primary else Color.Transparent,
            contentColor = when {
                isPicked -> colors.onPrimary
                band != null -> colors.onSecondaryContainer
                !isEnabled -> colors.outline
                isToday -> colors.primary
                else -> colors.onSurface
            },
            border = if (isToday && !isPicked) BorderStroke(1.dp, colors.primary) else null
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .selectable(isPicked, isEnabled, Role.RadioButton) { onPick(day) }
                    .size(40.dp)
            ) {
                Text(
                    text = "${day.dayOfMonth}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = description }
                )
            }
        }
    }
}
