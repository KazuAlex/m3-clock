// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.Snooze
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.DayPicker
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.OptionRow
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.components.fadeOver
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.icon
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.ring.ScanScreen
import io.gitlab.kazualex.m3clock.ui.sound.AlertScreen
import io.gitlab.kazualex.m3clock.ui.sound.alertText
import io.gitlab.kazualex.m3clock.ui.sound.icon
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlinx.serialization.json.Json

val AlarmSaver = Saver<Alarm, String>({ Json.encodeToString(it) }, { Json.decodeFromString<Alarm>(it) })

/** What is open over the editor. */
private enum class EditPart { None, Sound, Challenge, Snooze, Scan }

@Composable
fun EditAlarmScreen(
    alarm: Alarm,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onPreview: (Alarm) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(alarm) }
    // To go back to it when the sheet is closed before a QR code is scanned.
    var before by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(alarm) }
    var part by rememberSaveable { mutableStateOf(EditPart.None) }
    // To find it as it was, scrolled at the same place, after a page that covers it.
    val editor = rememberSaveableStateHolder()

    // The sheets open over the editor, the other parts take its place.
    val page = part.takeIf { it == EditPart.Scan || it == EditPart.Sound } ?: EditPart.None
    AnimatedPages(page, modifier, transform = { _, to -> slideThrough(to != EditPart.None) }) { shown ->
        when (shown) {
            EditPart.Scan -> {
                BackHandler { part = EditPart.Challenge }
                ScanScreen(
                    title = stringResource(R.string.save_a_code),
                    text = stringResource(R.string.save_a_code_text),
                    onCode = {
                        draft = draft.copy(challenge = draft.challenge.copy(qrCode = it))
                        part = EditPart.Challenge
                    },
                    onClose = { part = EditPart.Challenge }
                )
            }

            EditPart.Sound -> AlertScreen(
                title = stringResource(R.string.sound_and_vibration),
                alert = draft.alert,
                onChange = { draft = draft.copy(alert = it) },
                onClose = { part = EditPart.None }
            )

            else -> {
                BackHandler(onBack = onClose)
                editor.SaveableStateProvider("editor") {
                    EditAlarm(
                        draft = draft,
                        onChange = { draft = it },
                        onOpen = {
                            before = draft
                            part = it
                        },
                        onPreview = { onPreview(draft) },
                        topBar = {
                            EditTopBar(
                                isNew = draft.id == Alarm.NEW_ID,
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
            onChange = { draft = draft.copy(challenge = it) },
            onScan = { part = EditPart.Scan },
            onDismiss = {
                if (!draft.challenge.isReady) draft = draft.copy(challenge = before.challenge)
                part = EditPart.None
            }
        )

        EditPart.Snooze -> SnoozeSheet(
            snooze = draft.snooze,
            onChange = { draft = draft.copy(snooze = it) },
            onDismiss = { part = EditPart.None }
        )

        else -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTopBar(isNew: Boolean, onSave: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    TopAppBar(
        title = {
            val title = stringResource(if (isNew) R.string.new_alarm else R.string.edit_alarm)
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close_without_saving))
            }
        },
        actions = {
            if (!isNew) {
                IconButton(onDelete) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_alarm))
                }
            }
            Button(onSave, Modifier.padding(start = 8.dp, end = 12.dp)) { Text(stringResource(R.string.save)) }
        }
    )
}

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
    Scaffold(modifier, topBar) { innerPadding ->
        SpreadColumn(Modifier.padding(innerPadding).imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimePart(
                    value = draft.hour,
                    description = stringResource(R.string.set_hour, "${draft.hour}"),
                    isSelected = !isMinuteShown,
                    onClick = { isMinuteShown = false }
                )
                Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                    Text(":", style = MaterialTheme.typography.displayLarge)
                }
                TimePart(
                    value = draft.minute,
                    description = stringResource(R.string.set_minutes, "${draft.minute}"),
                    isSelected = isMinuteShown,
                    onClick = { isMinuteShown = true }
                )
            }
            AnimatedPages(isMinuteShown, transform = { _, _ -> fadeOver() }) { isMinute ->
                if (isMinute) {
                    MinuteDial(draft.minute, onPick = { onChange(draft.copy(minute = it)) })
                } else {
                    HourDial(
                        hour = draft.hour,
                        onTurn = { onChange(draft.copy(hour = it)) },
                        onPick = {
                            onChange(draft.copy(hour = it))
                            isMinuteShown = true
                        }
                    )
                }
            }
            OutlinedTextField(
                value = draft.label,
                onValueChange = { onChange(draft.copy(label = it)) },
                label = { Text(stringResource(R.string.label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )
            DayPicker(draft.days, onChange = { onChange(draft.copy(days = it)) })
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OpenRow(
                    icon = draft.alert.icon,
                    title = stringResource(R.string.sound),
                    subtitle = alertText(draft.alert),
                    index = 0,
                    onClick = { onOpen(EditPart.Sound) }
                )
                OpenRow(
                    icon = draft.challenge.type.icon,
                    title = stringResource(R.string.challenge),
                    subtitle = challengeText(draft.challenge),
                    index = 1,
                    onClick = { onOpen(EditPart.Challenge) }
                )
                OpenRow(
                    icon = R.drawable.ic_snooze,
                    title = stringResource(R.string.snooze),
                    subtitle = snoozeText(draft.snooze),
                    index = 2,
                    onClick = { onOpen(EditPart.Snooze) }
                )
            }
            BigButton(
                onClick = onPreview,
                height = 56.dp,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                val style = MaterialTheme.typography.titleMedium
                IconAndText(R.drawable.ic_play, stringResource(R.string.preview_alarm), style, iconSize = 24.dp)
            }
            Spacer(Modifier.height(4.dp))
        }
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
private fun OpenRow(icon: Int, title: String, subtitle: String, index: Int, onClick: () -> Unit) {
    OptionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        shape = groupShape(index, 3),
        minHeight = 60.dp,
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
    M3ClockTheme { EditAlarmScreen(Alarm(id = 1), onSave = {}, onDelete = {}, onPreview = {}, onClose = {}) }
}
