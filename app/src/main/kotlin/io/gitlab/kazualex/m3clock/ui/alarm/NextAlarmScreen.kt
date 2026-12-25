// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.WavyClock
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.longDate
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.span
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

/** The time and the next alarm in large, next to the list of a tablet. */
@Composable
internal fun NextAlarmScreen(state: AppState, clockScale: Float, modifier: Modifier = Modifier) {
    val now = currentMillis()
    val context = LocalContext.current
    Pane(modifier.fillMaxSize(), MaterialTheme.colorScheme.primaryContainer) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = longDate(now, LocalConfiguration.current.locales[0]),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            WavyClock(Modifier.weight(1f, fill = false).padding(vertical = 16.dp), clockScale)
            val next = state.nextAlarm
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.ic_alarm), null)
                    Text(
                        text = next?.let { (at, alarm) -> "${clockTime(at)}, ${context.nameOf(alarm)}" }
                            ?: stringResource(R.string.no_alarm),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (next != null) {
                    Text(
                        text = stringResource(R.string.in_duration, context.span(next.first - now)),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun NextAlarmPreview() {
    M3ClockTheme { NextAlarmScreen(AppState(listOf(Alarm(1, 6, 45, "Work", nextAt = 1))), clockScale = 1f) }
}
