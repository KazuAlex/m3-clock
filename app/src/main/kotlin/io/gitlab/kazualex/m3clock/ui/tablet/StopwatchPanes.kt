// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes
import io.gitlab.kazualex.m3clock.ui.stopwatch.Elapsed
import io.gitlab.kazualex.m3clock.ui.stopwatch.Laps
import io.gitlab.kazualex.m3clock.ui.stopwatch.StopwatchButtons

/** The time, with the laps on the right or below. */
@Composable
internal fun StopwatchPanes(isWide: Boolean, stopwatch: Stopwatch, events: HomeEvents) {
    TwoPanes(
        isWide = isWide,
        sideSize = if (isWide) 400.dp else 440.dp,
        isSideFirst = false,
        side = {
            TitledPane(stringResource(R.string.laps)) {
                if (stopwatch.laps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_laps, stringResource(R.string.lap)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                } else {
                    Laps(stopwatch, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp))
                }
            }
        },
        main = {
            TitledPane(stringResource(R.string.title_stopwatch)) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Elapsed(
                        stopwatch = stopwatch,
                        maxScale = if (isWide) 1.45f else 1.7f,
                        modifier = Modifier.weight(1f, fill = false).padding(bottom = 24.dp)
                    )
                    StopwatchButtons(
                        stopwatch = stopwatch,
                        onChange = events.onChange,
                        onNeedNotifications = events.onNeedNotifications,
                        modifier = Modifier.widthIn(max = 480.dp)
                    )
                }
            }
        }
    )
}
