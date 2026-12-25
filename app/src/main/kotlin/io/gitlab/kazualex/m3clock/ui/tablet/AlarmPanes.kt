// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.Alarms
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.alarm.NextAlarmScreen
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes

/** The list with the next alarm, which gives its place to the editor. On a tall tablet, the editor takes both. */
@Composable
internal fun AlarmPanes(
    isWide: Boolean,
    state: AppState,
    edited: Alarm?,
    events: HomeEvents,
    editor: @Composable (Alarm) -> Unit
) {
    PanePages(isWide, edited, isOpen = { it != null }) { shown ->
        val list = @Composable {
            TitledPane(stringResource(R.string.tab_alarm)) { Alarms(state, events, selectedId = shown?.id) }
        }
        val nextAlarm = @Composable { NextAlarmScreen(state, clockScale = if (isWide) 1.35f else 0.8f) }
        val details = @Composable {
            AnimatedPages(shown, contentKey = { it != null }) { if (it == null) nextAlarm() else Pane { editor(it) } }
        }
        TwoPanes(
            isWide = isWide,
            sideSize = if (isWide) 400.dp else 480.dp,
            isSideFirst = true,
            side = if (isWide) list else nextAlarm.takeIf { shown == null },
            main = if (isWide || shown != null) details else list
        )
    }
}
