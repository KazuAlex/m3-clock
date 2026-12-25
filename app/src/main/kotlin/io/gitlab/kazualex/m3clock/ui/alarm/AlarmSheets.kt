// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.Snooze
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.GroupTitle
import io.gitlab.kazualex.m3clock.ui.components.MainButton
import io.gitlab.kazualex.m3clock.ui.components.Segment
import io.gitlab.kazualex.m3clock.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3clock.ui.components.Sheet
import io.gitlab.kazualex.m3clock.ui.components.SheetGroup
import io.gitlab.kazualex.m3clock.ui.components.SwitchRow
import io.gitlab.kazualex.m3clock.ui.components.TitleAndSubtitle
import io.gitlab.kazualex.m3clock.ui.components.Unfolding
import io.gitlab.kazualex.m3clock.ui.descriptionRes
import io.gitlab.kazualex.m3clock.ui.icon
import io.gitlab.kazualex.m3clock.ui.nameRes

@Composable
fun ChallengeSheet(
    challenge: Challenge,
    onChange: (Challenge) -> Unit,
    onScan: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Sheet(stringResource(R.string.challenge), onDismiss, modifier) { close ->
        Column(Modifier.selectableGroup()) {
            ChallengeType.entries.forEach { type ->
                val isSelected = type == challenge.type
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(isSelected, role = Role.RadioButton) { onChange(challenge.copy(type = type)) }
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(isSelected, onClick = null)
                    TitleAndSubtitle(
                        title = stringResource(type.nameRes),
                        subtitle = stringResource(type.descriptionRes),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(painterResource(type.icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val groupModifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
        AnimatedPages(challenge, contentKey = { it.type }) {
            when (it.type) {
                ChallengeType.None -> Spacer(Modifier.fillMaxWidth())
                ChallengeType.Math -> MathOptions(it, onChange, groupModifier)
                ChallengeType.Qr -> CodeOptions(it.qrCode != null, onScan, groupModifier)
            }
        }
        MainButton(
            text = stringResource(R.string.done),
            onClick = close,
            enabled = challenge.isReady,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)
        )
    }
}

@Composable
private fun MathOptions(challenge: Challenge, onChange: (Challenge) -> Unit, modifier: Modifier = Modifier) {
    SheetGroup(modifier) {
        GroupTitle(stringResource(R.string.difficulty))
        SegmentedChoice(
            segments = MathLevel.entries.map { Segment(it, stringResource(it.nameRes)) },
            selected = challenge.level,
            onSelect = { onChange(challenge.copy(level = it)) }
        )
        Row {
            Text(
                text = stringResource(R.string.example),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).alignByBaseline()
            )
            Text(
                challenge.level.example,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.alignByBaseline()
            )
        }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.number_of_sums),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(
                onClick = { onChange(challenge.copy(sums = challenge.sums - 1)) },
                enabled = challenge.sums > Challenge.SUMS_RANGE.first
            ) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.fewer_sums))
            }
            Text(
                text = "${challenge.sums}",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 48.dp)
            )
            FilledTonalIconButton(
                onClick = { onChange(challenge.copy(sums = challenge.sums + 1)) },
                enabled = challenge.sums < Challenge.SUMS_RANGE.last
            ) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.more_sums))
            }
        }
    }
}

private val MathLevel.example
    get() = when (this) {
        MathLevel.Easy -> "7 + 5"
        MathLevel.Medium -> "17 + 26"
        MathLevel.Hard -> "14 × 7 + 23"
    }

@Composable
private fun CodeOptions(hasCode: Boolean, onScan: () -> Unit, modifier: Modifier = Modifier) {
    SheetGroup(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(if (hasCode) R.drawable.ic_check else R.drawable.ic_qr_code),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.run { if (hasCode) primary else onSurfaceVariant }
            )
            Text(
                text = stringResource(if (hasCode) R.string.code_saved else R.string.code_none),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onScan,
                colors = if (hasCode) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors()
            ) {
                Text(stringResource(if (hasCode) R.string.code_change else R.string.code_scan))
            }
        }
        Text(
            text = stringResource(R.string.code_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SnoozeSheet(snooze: Snooze, onChange: (Snooze) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Sheet(stringResource(R.string.snooze), onDismiss, modifier) { close ->
        Row(
            modifier = Modifier
                .toggleable(snooze.enabled, role = Role.Switch) { onChange(snooze.copy(enabled = it)) }
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.snooze_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Switch(snooze.enabled, onCheckedChange = null)
        }
        Unfolding(snooze.enabled) {
            SheetGroup(Modifier.padding(horizontal = 24.dp)) {
                SnoozeChoices(snooze, onChange)
            }
        }
        MainButton(
            text = stringResource(R.string.done),
            onClick = close,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)
        )
    }
}

@Composable
private fun ColumnScope.SnoozeChoices(snooze: Snooze, onChange: (Snooze) -> Unit) {
    GroupTitle(stringResource(R.string.snooze_duration))
    SegmentedChoice(
        segments = Snooze.MINUTES.map { Segment(it, "$it", stringResource(R.string.duration_minutes, it)) },
        selected = snooze.minutes,
        onSelect = { onChange(snooze.copy(minutes = it)) }
    )
    GroupTitle(stringResource(R.string.snooze_max_times), Modifier.padding(top = 8.dp))
    SegmentedChoice(
        segments = Snooze.MAX_TIMES.map {
            if (it == null) Segment(null, "∞", stringResource(R.string.no_limit)) else Segment(it, "$it")
        },
        selected = snooze.maxTimes,
        onSelect = { onChange(snooze.copy(maxTimes = it)) }
    )
}

/** The same choices as in [SnoozeSheet], straight in the editor. */
@Composable
internal fun SnoozeCard(snooze: Snooze, text: String, onChange: (Snooze) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            SwitchRow(
                icon = R.drawable.ic_snooze,
                title = stringResource(R.string.snooze),
                subtitle = text,
                checked = snooze.enabled,
                onChange = { onChange(snooze.copy(enabled = it)) },
                shape = RectangleShape
            )
            Unfolding(snooze.enabled) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { SnoozeChoices(snooze, onChange) }
            }
        }
    }
}
