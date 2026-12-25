// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.components.BackButton
import io.gitlab.kazualex.m3clock.ui.components.PageTopBar
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes
import io.gitlab.kazualex.m3clock.ui.timer.NewTimer
import io.gitlab.kazualex.m3clock.ui.timer.TimerGrid

/** The timers, with the keypad always next to them on a wide tablet, or in their place on a tall one. */
@Composable
internal fun TimerPanes(
    isWide: Boolean,
    state: AppState,
    isAdding: Boolean,
    onCloseNew: () -> Unit,
    events: HomeEvents
) {
    PanePages(isWide, isAdding || state.timers.isEmpty(), isOpen = { it }) { shown ->
        val timers = @Composable {
            TitledPane(stringResource(R.string.tab_timer)) {
                TimerGrid(
                    timers = state.timers,
                    largestRing = if (isWide) 1.4f else 1.65f,
                    onChange = { timer, change -> events.onChange { now, _ -> changeTimer(timer.id) { change(now) } } },
                    onRemove = events.onRemoveTimer
                )
            }
        }
        val newTimer = @Composable {
            Pane {
                Column {
                    val back: (@Composable () -> Unit)? =
                        if (isWide || state.timers.isEmpty()) null else ({ BackButton(onCloseNew) })
                    PageTopBar(stringResource(R.string.new_timer), navigationIcon = back)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NewTimer(
                            onStart = { duration, preset ->
                                events.startTimer(duration, preset)
                                onCloseNew()
                            },
                            modifier = Modifier.widthIn(max = 480.dp).heightIn(max = 820.dp)
                        )
                    }
                }
            }
        }
        TwoPanes(
            isWide = isWide,
            sideSize = 420.dp,
            isSideFirst = false,
            side = newTimer.takeIf { isWide || shown },
            main = timers.takeIf { isWide || !shown }
        )
    }
}
