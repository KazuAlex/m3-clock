// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.capitalized
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.CalendarCard
import io.gitlab.kazualex.m3clock.ui.components.Sheet
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.dayInSentence
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.repeatText
import io.gitlab.kazualex.m3clock.ui.time
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The pause that is suggested first, in days. */
private const val USUAL_PAUSE = 7L

/**
 * Chooses the first day this alarm can ring again, or to skip its next ring only. It gives no day to end the pause
 * now.
 */
@Composable
fun PauseSheet(
    alarm: Alarm,
    onPause: (LocalDate?) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val now = currentMillis()
    val today = dayAt(now, zone)
    val start = alarm.pauseStart(now, zone)
    val allowed = start.plusDays(1)..start.plusDays(Alarm.MAX_PAUSE)
    // Not read again: the alarm is already paused while the sheet closes.
    val wasPaused = rememberSaveable { alarm.isPausedAt(now, zone) }
    var chosen by rememberSaveable {
        // A skip is not a number of days to start from.
        val paused = alarm.pausedUntil?.takeIf { wasPaused && alarm.skippedAt == null }
        mutableStateOf(paused ?: start.plusDays(USUAL_PAUSE))
    }
    // The first day can change while the sheet is open.
    val end = chosen.coerceIn(allowed)

    val repeat = context.repeatText(alarm.days, LocalConfiguration.current.locales[0])
    Sheet(
        title = stringResource(R.string.pause_alarm),
        onDismiss = onDismiss,
        modifier = modifier,
        subtitle = "${context.nameOf(alarm)}, $repeat, ${alarm.time}",
        dialogWidth = 440.dp
    ) { close ->
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val next = alarm.withPause(null).nextAfter(now, zone)
            if (next != null) {
                SkipNext(
                    whenText = stringResource(
                        R.string.day_at_time,
                        context.dayInSentence(dayAt(next, zone), today),
                        alarm.time
                    ),
                    onClick = {
                        onSkip()
                        close()
                    }
                )
            }
            PauseLength(
                days = ChronoUnit.DAYS.between(start, end).toInt(),
                onChange = { chosen = start.plusDays(it.toLong()) }
            )
            CalendarCard(
                picked = end,
                onPick = { chosen = it },
                today = today,
                allowed = allowed,
                bandStart = start,
                hint = stringResource(R.string.pause_hint)
            )
            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                val back = alarm.withPause(end).nextAfter(now, zone)?.let { dayAt(it, zone) } ?: end
                Text(
                    text = stringResource(R.string.rings_again_on, context.dayInSentence(back, today), alarm.time),
                    style = MaterialTheme.typography.titleMedium
                )
                val skipped = alarm.skippedBetween(start, end)
                Text(
                    text = if (skipped == 0) {
                        stringResource(R.string.no_alarm_skipped)
                    } else {
                        pluralStringResource(R.plurals.alarms_skipped, skipped, skipped)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wasPaused) {
                    BigButton(
                        onClick = {
                            onPause(null)
                            close()
                        },
                        height = 56.dp,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.resume_now), style = MaterialTheme.typography.titleMedium) }
                }
                BigButton(
                    onClick = {
                        onPause(end)
                        close()
                    },
                    height = 56.dp,
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.pause), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** The shortest pause, without counting days. */
@Composable
private fun SkipNext(whenText: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_skip_next), null)
            Column {
                Text(stringResource(R.string.skip_only_next), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = whenText.capitalized(LocalConfiguration.current.locales[0]),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun PauseLength(days: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.pause_for),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(onClick = { onChange(days - 1) }, enabled = days > 1) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.day_less))
            }
            Text(
                text = pluralStringResource(R.plurals.days, days, days),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 88.dp)
            )
            FilledTonalIconButton(onClick = { onChange(days + 1) }, enabled = days < Alarm.MAX_PAUSE) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.day_more))
            }
        }
    }
}
