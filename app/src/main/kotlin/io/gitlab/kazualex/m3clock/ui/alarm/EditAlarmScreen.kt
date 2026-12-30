// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.Snooze
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.WindowLayout
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.CoverScreen
import io.gitlab.kazualex.m3clock.ui.components.DayPicker
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.OptionRow
import io.gitlab.kazualex.m3clock.ui.components.PageTopBar
import io.gitlab.kazualex.m3clock.ui.components.SpaceBetweenAtLeast
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.components.fadeOver
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.icon
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.ring.ScanScreen
import io.gitlab.kazualex.m3clock.ui.shortDate
import io.gitlab.kazualex.m3clock.ui.sound.AlertScreen
import io.gitlab.kazualex.m3clock.ui.sound.alertText
import io.gitlab.kazualex.m3clock.ui.sound.icon
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.weekdayInSentence
import io.gitlab.kazualex.m3clock.ui.windowLayout
import java.time.ZoneId
import kotlinx.serialization.json.Json

val AlarmSaver = Saver<Alarm, String>({ Json.encodeToString(it) }, { Json.decodeFromString<Alarm>(it) })

/** What is open over the editor. */
private enum class EditPart { None, Sound, Challenge, Snooze, Pause, Date, Scan }

/** The [draft] is the alarm being edited. It belongs to the caller, which can keep it while this screen moves. */
@Composable
fun EditAlarmScreen(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onPreview: (Alarm) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // To go back to it when the sheet is closed before a QR code is scanned.
    var before by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(draft) }
    var part by rememberSaveable { mutableStateOf(EditPart.None) }
    // To find it as it was, scrolled at the same place, after a page that covers it.
    val editor = rememberSaveableStateHolder()

    val scanner = @Composable {
        ScanScreen(
            title = stringResource(R.string.save_a_code),
            text = stringResource(R.string.save_a_code_text),
            onCode = {
                onChange(draft.copy(challenge = draft.challenge.copy(qrCode = it)))
                part = EditPart.Challenge
            },
            onClose = { part = EditPart.Challenge }
        )
    }
    val isTablet = windowLayout().isTablet

    // The sheets open over the editor, the other parts take its place. The camera covers the whole tablet.
    val page = part.takeIf { it == EditPart.Sound || (it == EditPart.Scan && !isTablet) } ?: EditPart.None
    AnimatedPages(page, modifier, transform = { _, to -> slideThrough(to != EditPart.None) }) { shown ->
        when (shown) {
            EditPart.Scan -> {
                BackHandler { part = EditPart.Challenge }
                scanner()
            }

            EditPart.Sound -> AlertScreen(
                title = stringResource(R.string.sound_and_vibration),
                alert = draft.alert,
                onChange = { onChange(draft.copy(alert = it)) },
                onClose = { part = EditPart.None }
            )

            else -> {
                BackHandler(onBack = onClose)
                editor.SaveableStateProvider("editor") {
                    EditAlarm(
                        draft = draft,
                        onChange = onChange,
                        onOpen = {
                            before = draft
                            part = it
                        },
                        onPreview = { onPreview(draft) },
                        topBar = {
                            EditTopBar(
                                draft = draft,
                                onSave = { onSave(draft.copy(label = draft.label.trim())) },
                                onDelete = { onDelete(draft) },
                                onClose = onClose
                            )
                        }
                    )
                }
            }
        }
    }

    when (part) {
        EditPart.Challenge -> ChallengeSheet(
            challenge = draft.challenge,
            onChange = { onChange(draft.copy(challenge = it)) },
            onScan = { part = EditPart.Scan },
            onDismiss = {
                if (!draft.challenge.isReady) onChange(draft.copy(challenge = before.challenge))
                part = EditPart.None
            }
        )

        EditPart.Snooze -> SnoozeSheet(
            snooze = draft.snooze,
            onChange = { onChange(draft.copy(snooze = it)) },
            onDismiss = { part = EditPart.None }
        )

        EditPart.Pause -> PauseSheet(
            alarm = draft,
            onPause = { onChange(draft.withPause(it)) },
            onSkip = { onChange(draft.skippingNext(System.currentTimeMillis(), ZoneId.systemDefault())) },
            onDismiss = { part = EditPart.None }
        )

        EditPart.Date -> ReminderDateSheet(
            reminder = draft,
            onChange = { onChange(draft.copy(date = it)) },
            onDismiss = { part = EditPart.None }
        )

        EditPart.Scan -> if (isTablet) CoverScreen(onDismiss = { part = EditPart.Challenge }) { scanner() }

        else -> Unit
    }
}

@Composable
private fun EditTopBar(draft: Alarm, onSave: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val isNew = draft.id == Alarm.NEW_ID
    val title = when {
        draft.isReminder -> if (isNew) R.string.new_reminder else R.string.edit_reminder
        else -> if (isNew) R.string.new_alarm else R.string.edit_alarm
    }
    PageTopBar(
        title = stringResource(title),
        navigationIcon = {
            IconButton(onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close_without_saving))
            }
        },
        actions = {
            if (!isNew) {
                IconButton(onDelete) {
                    val description = if (draft.isReminder) R.string.delete_reminder else R.string.delete_alarm
                    Icon(painterResource(R.drawable.ic_delete), stringResource(description))
                }
            }
            Button(onSave, Modifier.padding(start = 8.dp, end = 12.dp), enabled = !draft.isTooLate()) {
                Text(stringResource(R.string.save))
            }
        }
    )
}

/** In one column, or in two on a tablet with enough room. */
@Composable
private fun EditAlarm(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onOpen: (EditPart) -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit
) {
    var isMinuteShown by rememberSaveable { mutableStateOf(false) }
    val time: @Composable ColumnScope.(Float) -> Unit = { dialScale ->
        TimeChoice(draft, onChange, isMinuteShown, onShowMinute = { isMinuteShown = it }, dialScale)
    }
    val layout = windowLayout()
    Scaffold(modifier, topBar) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier.padding(innerPadding).imePadding().fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                !layout.isTablet -> SpreadColumn {
                    time(1f)
                    AlarmOptions(draft, onChange, onOpen, onPreview, isTablet = false)
                    Spacer(Modifier.height(4.dp))
                }

                layout != WindowLayout.WideTablet || maxWidth < TWO_COLUMNS_WIDTH -> SpreadColumn(
                    modifier = Modifier.widthIn(max = 592.dp),
                    arrangement = SpaceBetweenAtLeast(12.dp)
                ) {
                    time(1.25f)
                    AlarmOptions(draft, onChange, onOpen, onPreview, isTablet = true)
                    Spacer(Modifier.height(8.dp))
                }

                else -> Row(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
                    SpreadColumn(
                        modifier = Modifier.width(minOf(354.dp, this@BoxWithConstraints.maxWidth - 16.dp - DAYS_WIDTH)),
                        arrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
                    ) { time(1.15f) }
                    SpreadColumn(Modifier.weight(1f), SpaceBetweenAtLeast(16.dp)) {
                        AlarmOptions(draft, onChange, onOpen, onPreview, isTablet = true)
                    }
                }
            }
        }
    }
}

private val TWO_COLUMNS_WIDTH = 660.dp

/** The seven days next to each other. */
private val DAYS_WIDTH = 368.dp

@Composable
private fun ColumnScope.TimeChoice(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    isMinuteShown: Boolean,
    onShowMinute: (Boolean) -> Unit,
    dialScale: Float
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TimePart(
            value = draft.hour,
            description = stringResource(R.string.set_hour, "${draft.hour}"),
            isSelected = !isMinuteShown,
            onClick = { onShowMinute(false) }
        )
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            Text(":", style = MaterialTheme.typography.displayLarge)
        }
        TimePart(
            value = draft.minute,
            description = stringResource(R.string.set_minutes, "${draft.minute}"),
            isSelected = isMinuteShown,
            onClick = { onShowMinute(true) }
        )
    }
    AnimatedPages(isMinuteShown, transform = { _, _ -> fadeOver() }) { isMinute ->
        if (isMinute) {
            MinuteDial(draft.minute, onPick = { onChange(draft.copy(minute = it)) }, maxScale = dialScale)
        } else {
            HourDial(
                hour = draft.hour,
                onTurn = { onChange(draft.copy(hour = it)) },
                onPick = {
                    onChange(draft.copy(hour = it))
                    onShowMinute(true)
                },
                maxScale = dialScale
            )
        }
    }
}

/** On a tablet, there is room for the choices of the snooze. */
@Composable
private fun ColumnScope.AlarmOptions(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onOpen: (EditPart) -> Unit,
    onPreview: () -> Unit,
    isTablet: Boolean
) {
    OutlinedTextField(
        value = draft.label,
        onValueChange = { onChange(draft.copy(label = it)) },
        label = { Text(stringResource(R.string.label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )
    if (draft.date == null) {
        DayPicker(draft.days, onChange = { onChange(draft.copy(days = it)) })
    } else {
        ReminderDate(draft, onChange = { onChange(draft.copy(date = it)) }, onOpenCalendar = { onOpen(EditPart.Date) })
    }
    val rows = if (isTablet) 2 else 3
    val rowHeight = if (isTablet) 68.dp else 60.dp
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OpenRow(
            icon = draft.alert.icon,
            title = stringResource(R.string.sound),
            subtitle = alertText(draft.alert),
            shape = groupShape(0, rows),
            minHeight = rowHeight,
            onClick = { onOpen(EditPart.Sound) }
        )
        OpenRow(
            icon = draft.challenge.type.icon,
            title = stringResource(R.string.challenge),
            subtitle = challengeText(draft.challenge),
            shape = groupShape(1, rows),
            minHeight = rowHeight,
            onClick = { onOpen(EditPart.Challenge) }
        )
        if (!isTablet) {
            OpenRow(
                icon = R.drawable.ic_snooze,
                title = stringResource(R.string.snooze),
                subtitle = snoozeText(draft.snooze),
                shape = groupShape(2, rows),
                minHeight = rowHeight,
                onClick = { onOpen(EditPart.Snooze) }
            )
        }
    }
    if (isTablet) {
        SnoozeCard(draft.snooze, snoozeText(draft.snooze), onChange = { onChange(draft.copy(snooze = it)) })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton(
            onClick = onPreview,
            height = 56.dp,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.weight(1f)
        ) {
            val text = stringResource(
                if (draft.canPause ||
                    draft.isReminder
                ) {
                    R.string.try_out
                } else {
                    R.string.preview_alarm
                }
            )
            IconAndText(R.drawable.ic_play, text, MaterialTheme.typography.titleMedium, iconSize = 24.dp)
        }
        if (draft.canPause) PauseButton(draft, onClick = { onOpen(EditPart.Pause) }, Modifier.weight(1f))
    }
}

/** Tells when the alarm rings again if it is paused, or the day of the ring it skips. */
@Composable
private fun PauseButton(draft: Alarm, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val now = currentMillis()
    val zone = ZoneId.systemDefault()
    val today = dayAt(now, zone)
    // As it would be saved: the ring to skip follows the time and the days being chosen.
    val saved = draft.withFreshPause(now, zone)
    val skips = saved.skippedAt
        ?.let { stringResource(R.string.skips_day, LocalContext.current.weekdayInSentence(dayAt(it, zone), today)) }
    val back = saved.takeIf { it.pausedUntil != null && skips == null }?.nextAfter(now, zone)
        ?.let { shortDate(dayAt(it, zone), today, LocalConfiguration.current.locales[0]) }
    val description = listOfNotNull(
        stringResource(R.string.pause_alarm),
        skips ?: back?.let { stringResource(R.string.back_on, it) }
    ).joinToString()
    val isPaused = skips != null || back != null
    BigButton(
        onClick = onClick,
        height = 56.dp,
        color = MaterialTheme.colorScheme.run { if (isPaused) tertiaryContainer else secondaryContainer },
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val text = skips ?: back ?: stringResource(R.string.pause)
        IconAndText(R.drawable.ic_pause_outline, text, MaterialTheme.typography.titleMedium, iconSize = 24.dp)
    }
}

@Composable
private fun TimePart(value: Int, description: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.run { if (isSelected) primaryContainer else surfaceContainerHighest },
        contentColor = MaterialTheme.colorScheme.run { if (isSelected) onPrimaryContainer else onSurface }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
                .size(width = 96.dp, height = 80.dp)
        ) {
            Text(
                text = "$value".padStart(2, '0'),
                style = MaterialTheme.typography.displayLarge,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { contentDescription = description }
            )
        }
    }
}

@Composable
private fun OpenRow(icon: Int, title: String, subtitle: String, shape: Shape, minHeight: Dp, onClick: () -> Unit) {
    OptionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        shape = shape,
        minHeight = minHeight,
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick)
    ) {
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun challengeText(challenge: Challenge) = if (challenge.type == ChallengeType.Math) {
    val level = stringResource(challenge.level.nameRes).lowercase()
    pluralStringResource(R.plurals.sums_with_level, challenge.sums, challenge.sums, level)
} else {
    stringResource(challenge.type.nameRes)
}

@Composable
private fun snoozeText(snooze: Snooze) = when {
    !snooze.enabled -> stringResource(R.string.snooze_off)
    snooze.maxTimes == null -> stringResource(R.string.snooze_no_limit, snooze.minutes)
    else -> pluralStringResource(R.plurals.snooze_up_to, snooze.maxTimes, snooze.minutes, snooze.maxTimes)
}

@PreviewLightDark
@Composable
private fun EditAlarmPreview() {
    M3ClockTheme {
        EditAlarmScreen(Alarm(id = 1), onChange = {}, onSave = {}, onDelete = {}, onPreview = {}, onClose = {})
    }
}
