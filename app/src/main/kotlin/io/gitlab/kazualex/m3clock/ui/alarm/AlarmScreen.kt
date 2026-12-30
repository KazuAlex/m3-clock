// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.ColumnsUpTo
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.dayAfterWord
import io.gitlab.kazualex.m3clock.ui.dayInSentence
import io.gitlab.kazualex.m3clock.ui.icon
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.repeatText
import io.gitlab.kazualex.m3clock.ui.shortDateInSentence
import io.gitlab.kazualex.m3clock.ui.span
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.time
import io.gitlab.kazualex.m3clock.ui.weekdayInSentence
import io.gitlab.kazualex.m3clock.ui.windowLayout
import java.time.DayOfWeek
import java.time.ZoneId

@Composable
fun AlarmScreen(
    state: AppState,
    missingPermission: AlarmPermission?,
    onFixPermission: (AlarmPermission) -> Unit,
    onEdit: (Alarm) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    onSkip: (Alarm) -> Unit,
    onDismissSnooze: (ActiveAlarm) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: Int? = null
) {
    val isTablet = windowLayout().isTablet
    Column(modifier.fillMaxSize()) {
        val now = currentMillis()
        Text(
            text =
                state.nextAlarmAt?.let { stringResource(R.string.next_alarm_in, LocalContext.current.span(it - now)) }
                    ?: stringResource(R.string.no_upcoming_alarm),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = if (isTablet) 24.dp else 16.dp)
        )
        LazyVerticalGrid(
            columns = if (isTablet) ColumnsUpTo(2, minWidth = 280.dp) else GridCells.Fixed(1),
            contentPadding =
                PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (isTablet) 16.dp else 112.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val wholeLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            // The list stays on its first item: without this one, what is added at the top would be out of sight.
            item(key = "top", span = wholeLine) { Spacer(Modifier.fillMaxWidth()) }
            if (missingPermission != null && state.alarms.isNotEmpty()) {
                item(key = "permission", span = wholeLine) {
                    PermissionCard(missingPermission, onFixPermission, Modifier.animateItem())
                }
            }
            items(
                items = state.active.filter { it.snoozedUntil != null },
                key = { "snoozed ${it.alarm.id}" },
                span = { wholeLine() }
            ) {
                SnoozedCard(it, onDismissSnooze, Modifier.animateItem())
            }
            val reminders = state.reminders
            if (reminders.isNotEmpty()) {
                item(key = "reminders", span = wholeLine) {
                    ReminderList(reminders, selectedId, onEdit, onEnable, Modifier.animateItem())
                }
            }
            items(state.alarms.filterNot { it.isReminder }, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    now = now,
                    isSelected = alarm.id == selectedId,
                    onEdit = { onEdit(alarm) },
                    onEnable = { onEnable(alarm, it) },
                    onSkip = { onSkip(alarm) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    permission: AlarmPermission,
    onFix: (AlarmPermission) -> Unit,
    modifier: Modifier = Modifier
) {
    ActionCard(
        icon = R.drawable.ic_notifications,
        title = stringResource(permission.title),
        text = stringResource(permission.text),
        action = stringResource(R.string.allow),
        onAction = { onFix(permission) },
        color = MaterialTheme.colorScheme.errorContainer,
        buttonColor = MaterialTheme.colorScheme.error,
        modifier = modifier
    )
}

@Composable
private fun SnoozedCard(active: ActiveAlarm, onDismiss: (ActiveAlarm) -> Unit, modifier: Modifier = Modifier) {
    ActionCard(
        icon = R.drawable.ic_snooze,
        title = LocalContext.current.nameOf(active.alarm),
        text = stringResource(R.string.rings_again_at, clockTime(active.snoozedUntil ?: 0)),
        action = stringResource(R.string.dismiss),
        onAction = { onDismiss(active) },
        color = MaterialTheme.colorScheme.tertiaryContainer,
        buttonColor = MaterialTheme.colorScheme.tertiary,
        modifier = modifier
    )
}

@Composable
private fun ActionCard(
    icon: Int,
    title: String,
    text: String,
    action: String,
    onAction: () -> Unit,
    color: Color,
    buttonColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = color) {
        Row(
            modifier = Modifier
                .heightIn(min = 80.dp)
                .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), null)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(buttonColor, contentColorFor(buttonColor)),
                contentPadding = PaddingValues(horizontal = 20.dp)
            ) {
                Text(action)
            }
        }
    }
}

/** An alarm that is paused or skips a ring shows when it is back, and the button that ends this. */
@Composable
private fun AlarmCard(
    alarm: Alarm,
    now: Long,
    isSelected: Boolean,
    onEdit: () -> Unit,
    onEnable: (Boolean) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val name = context.nameOf(alarm)
    val backAt = alarm.nextAt.takeIf { alarm.isPausedAt(now, zone) }
    val skipped = alarm.skippedAt.takeIf { backAt != null }
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(
        when {
            skipped != null -> colors.secondaryContainer
            alarm.enabled && backAt == null -> colors.primaryContainer
            else -> colors.surfaceContainerHigh
        }
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = color,
        contentColor = when {
            skipped != null -> colors.onSecondaryContainer
            alarm.enabled && backAt == null -> colors.onPrimaryContainer
            else -> colors.onSurfaceVariant
        },
        border = if (isSelected) BorderStroke(3.dp, colors.primary) else null
    ) {
        val editLabel = stringResource(R.string.edit_alarm_named, name, alarm.time)
        Row(
            modifier = Modifier
                .clickable(onClickLabel = editLabel, onClick = onEdit)
                .height(IntrinsicSize.Min)
                .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(alarm.time, style = MaterialTheme.typography.displayLarge, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (backAt != null) {
                        HoldLabel(backAt, skipped, now)
                    } else {
                        Text(
                            text = context.repeatText(alarm.days, LocalConfiguration.current.locales[0]),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (alarm.challenge.type != ChallengeType.None) ChallengeLabel(alarm.challenge)
                    }
                }
            }
            if (backAt != null) {
                val label = stringResource(if (skipped != null) R.string.ring_anyway else R.string.resume_alarm, name)
                FilledTonalButton(
                    onClick = { onEnable(true) },
                    colors = if (skipped != null) {
                        ButtonDefaults.filledTonalButtonColors(colors.surface, colors.onSurface)
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier.semantics { contentDescription = label }
                ) {
                    Text(stringResource(if (skipped != null) R.string.undo else R.string.resume))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    val switchLabel = stringResource(R.string.turn_on_alarm, name)
                    Switch(
                        checked = alarm.enabled,
                        onCheckedChange = onEnable,
                        modifier = Modifier.semantics { contentDescription = switchLabel }
                    )
                    if (alarm.enabled && alarm.canPause) SkipButton(alarm, name, now, onSkip)
                }
            }
        }
    }
}

/** Under the switch, in the corner of the card. */
@Composable
private fun SkipButton(alarm: Alarm, name: String, now: Long, onClick: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val day = LocalContext.current.dayInSentence(dayAt(alarm.nextAt ?: now, zone), dayAt(now, zone))
    val label = stringResource(R.string.skip_once_named, name, day, alarm.time)
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
        contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
        modifier = Modifier
            .overflow(12.dp)
            .height(48.dp)
            .semantics { contentDescription = label }
    ) {
        Icon(painterResource(R.drawable.ic_skip_next), null, Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.skip_once), maxLines = 1)
    }
}

/** Lets a button go this far over the padding at the end and at the bottom of what holds it. */
private fun Modifier.overflow(size: Dp) = layout { measurable, constraints ->
    val extra = size.roundToPx()
    val placeable = measurable.measure(constraints.offset(extra, extra))
    layout(placeable.width - extra, placeable.height - extra) { placeable.placeRelative(0, 0) }
}

/** "Back Mon, Jan 4" for an alarm that is paused, "Skips today, back tomorrow" when it [skipped] only one ring. */
@Composable
private fun HoldLabel(backAt: Long, skipped: Long?, now: Long) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val today = dayAt(now, zone)
    val back = dayAt(backAt, zone)
    val text = if (skipped != null) {
        val day = context.weekdayInSentence(dayAt(skipped, zone), today)
        stringResource(R.string.skips_day_back, day, context.dayAfterWord(back, today))
    } else {
        stringResource(R.string.back_on, shortDateInSentence(back, today, LocalConfiguration.current.locales[0]))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = if (skipped != null) R.drawable.ic_skip_next else R.drawable.ic_pause_outline
        Icon(painterResource(icon), null, Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChallengeLabel(challenge: Challenge) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(challenge.type.icon), null, Modifier.size(18.dp))
        Text(stringResource(challenge.type.nameRes), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

@PreviewLightDark
@Composable
private fun AlarmPreview() {
    val weekdays = DayOfWeek.entries.take(5).toSet()
    val work = Alarm(1, 6, 45, "Work", weekdays, challenge = Challenge(ChallengeType.Math), nextAt = 1)
    val run = Alarm(2, 8, 30, "Run", setOf(DayOfWeek.SATURDAY), enabled = false)
    M3ClockTheme {
        Surface {
            AlarmScreen(
                state = AppState(listOf(work, run), active = listOf(ActiveAlarm(work, 0, snoozedUntil = 1))),
                missingPermission = AlarmPermission.Notifications,
                onFixPermission = {},
                onEdit = {},
                onEnable = { _, _ -> },
                onSkip = {},
                onDismissSnooze = {}
            )
        }
    }
}
