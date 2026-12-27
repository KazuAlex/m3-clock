// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.components.CalendarCard
import io.gitlab.kazualex.m3clock.ui.components.GroupTitle
import io.gitlab.kazualex.m3clock.ui.components.MainButton
import io.gitlab.kazualex.m3clock.ui.components.Segment
import io.gitlab.kazualex.m3clock.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3clock.ui.components.Sheet
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.dayInSentence
import io.gitlab.kazualex.m3clock.ui.dayText
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.shortDate
import io.gitlab.kazualex.m3clock.ui.time
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** From that many reminders, only the first ones are shown. */
private const val MANY = 5
private const val SHOWN_FIRST = 3

/** How far a reminder can be. */
private const val CALENDAR_YEARS = 10L

@Composable
private fun currentDay(): LocalDate = dayAt(currentMillis(), ZoneId.systemDefault())

/** A reminder of the past cannot ring any more. */
@Composable
internal fun Alarm.isTooLate() = isReminder && nextAfter(currentMillis(), ZoneId.systemDefault()) == null

/** The reminders, above the alarms. */
@Composable
internal fun ReminderList(
    reminders: List<Alarm>,
    selectedId: Int?,
    onEdit: (Alarm) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val shown = if (isWhole || reminders.size < MANY) reminders else reminders.take(SHOWN_FIRST)
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        GroupTitle(stringResource(R.string.reminders), Modifier.padding(start = 8.dp, bottom = 6.dp))
        shown.forEachIndexed { index, reminder ->
            ReminderRow(
                reminder = reminder,
                isSelected = reminder.id == selectedId,
                top = if (index == 0) 20.dp else 4.dp,
                bottom = if (index == shown.lastIndex) 20.dp else 4.dp,
                onEdit = { onEdit(reminder) },
                onEnable = { onEnable(reminder, it) }
            )
        }
        if (shown.size < reminders.size) {
            TextButton(onClick = { isWhole = true }, Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.show_all, reminders.size))
            }
        }
    }
}

/** With these [top] and [bottom] corners. */
@Composable
private fun ReminderRow(
    reminder: Alarm,
    isSelected: Boolean,
    top: Dp,
    bottom: Dp,
    onEdit: () -> Unit,
    onEnable: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val name = context.nameOf(reminder)
    val day = reminder.date?.let { context.dayText(it, currentDay()) }.orEmpty()
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = if (reminder.enabled) colors.secondaryContainer else colors.surfaceContainerHigh,
        contentColor = if (reminder.enabled) colors.onSecondaryContainer else colors.onSurfaceVariant,
        border = if (isSelected) BorderStroke(3.dp, colors.primary) else null
    ) {
        val editLabel = stringResource(R.string.edit_alarm_named, "$name, $day", reminder.time)
        Row(
            modifier = Modifier
                .clickable(onClickLabel = editLabel, onClick = onEdit)
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 24.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(reminder.time, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(day, style = MaterialTheme.typography.bodyMedium)
            }
            val switchLabel = stringResource(R.string.turn_on_alarm, name)
            Switch(
                checked = reminder.enabled,
                onCheckedChange = onEnable,
                modifier = Modifier.semantics { contentDescription = switchLabel }
            )
        }
    }
}

private enum class DateChoice { Today, Tomorrow, Other }

/** The day of a reminder, in place of the days of the week of an alarm. */
@Composable
internal fun ReminderDate(
    reminder: Alarm,
    onChange: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = currentDay()
    val date = reminder.date ?: today
    val selected = when (date) {
        today -> DateChoice.Today
        today.plusDays(1) -> DateChoice.Tomorrow
        else -> DateChoice.Other
    }
    val pickDate = stringResource(R.string.pick_date)
    val otherDay = shortDate(date, today, LocalConfiguration.current.locales[0]).takeIf { selected == DateChoice.Other }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SegmentedChoice(
            segments = listOf(
                Segment(DateChoice.Today, stringResource(R.string.today)),
                Segment(DateChoice.Tomorrow, stringResource(R.string.tomorrow)),
                Segment(
                    value = DateChoice.Other,
                    label = otherDay ?: pickDate,
                    description = listOfNotNull(pickDate, otherDay).joinToString(),
                    icon = R.drawable.ic_calendar
                )
            ),
            selected = selected,
            onSelect = {
                when (it) {
                    DateChoice.Today -> onChange(today)
                    DateChoice.Tomorrow -> onChange(today.plusDays(1))
                    DateChoice.Other -> onOpenCalendar()
                }
            },
            isLastWide = true
        )
        if (reminder.isTooLate()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Text(
                    text = stringResource(R.string.reminder_too_late),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun ReminderDateSheet(
    reminder: Alarm,
    onChange: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = currentDay()
    val date = (reminder.date ?: today).coerceAtLeast(today)
    Sheet(
        title = stringResource(R.string.reminder_date),
        onDismiss = onDismiss,
        modifier = modifier,
        subtitle = stringResource(R.string.rings_once_at, reminder.time),
        dialogWidth = 440.dp
    ) { close ->
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CalendarCard(
                picked = date,
                onPick = onChange,
                today = today,
                allowed = today..today.plusYears(CALENDAR_YEARS)
            )
            Column(Modifier.padding(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.rings_on,
                        LocalContext.current.dayInSentence(date, today),
                        reminder.time
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                val days = ChronoUnit.DAYS.between(today, date).toInt()
                Text(
                    text = if (days == 0) {
                        stringResource(R.string.today)
                    } else {
                        pluralStringResource(R.plurals.in_days, days, days)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MainButton(
                text = stringResource(R.string.done),
                onClick = {
                    onChange(date)
                    close()
                }
            )
        }
    }
}
