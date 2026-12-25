// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.Clocks
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.Screen
import io.gitlab.kazualex.m3clock.ui.Sleep
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3clock.ui.stopwatch.StopwatchScreen
import io.gitlab.kazualex.m3clock.ui.timer.NewTimer
import io.gitlab.kazualex.m3clock.ui.timer.TimerScreen
import io.gitlab.kazualex.m3clock.ui.world.AddCityScreen

/** Where the user is. The settings cover the tab, the other screens belong to it. */
internal data class Place(val tab: Tab, val screen: Screen) {
    val shownTab get() = tab.takeIf { screen != Screen.Settings }
}

/** The whole app on a tablet: the tabs on the side, and one or two panes. */
@Composable
internal fun TabletScreen(
    isWide: Boolean,
    state: AppState,
    place: Place,
    events: HomeEvents,
    onSelectTab: (Tab) -> Unit,
    onGoHome: () -> Unit,
    editor: @Composable (Alarm) -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    var isEditingClocks by rememberSaveable { mutableStateOf(false) }
    var isAddingTimer by rememberSaveable { mutableStateOf(false) }
    fun select(tab: Tab) {
        isEditingClocks = false
        isAddingTimer = false
        onSelectTab(tab)
    }

    BackHandler(enabled = place != Place(Tab.Alarm, Screen.Home)) {
        when {
            place.screen != Screen.Home -> onGoHome()
            isEditingClocks -> isEditingClocks = false
            isAddingTimer -> isAddingTimer = false
            else -> select(Tab.Alarm)
        }
    }

    val isHome = place.screen == Screen.Home
    val addAction = when (place.shownTab) {
        Tab.Alarm -> AddAction(R.string.add_alarm) { events.onEdit(Alarm(alert = state.defaultAlert)) }
            .takeIf { isWide || isHome }

        Tab.World -> AddAction(R.string.add_city, events.onAddCity).takeIf { isHome && state.cities.isNotEmpty() }

        Tab.Timer -> AddAction(R.string.add_timer) { isAddingTimer = true }
            .takeIf { !isAddingTimer && state.timers.isNotEmpty() }

        else -> null
    }

    val margins = WindowInsets(top = 24.dp, right = 16.dp, bottom = 16.dp)
    Row(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).union(margins))
    ) {
        TabRail(place.shownTab, addAction, onSelect = ::select, onOpenSettings = events.onOpenSettings)
        Box(Modifier.weight(1f)) {
            AnimatedPages(place, Modifier.fillMaxSize(), contentKey = { it.shownTab }) { shown ->
                when (shown.shownTab) {
                    Tab.Alarm -> AlarmPanes(isWide, state, (shown.screen as? Screen.Edit)?.alarm, events, editor)

                    Tab.World -> if (shown.screen == Screen.AddCity) {
                        Pane {
                            AddCityScreen(
                                chosen = state.cities,
                                onChoose = { city, isChosen ->
                                    events.onChange { _, _ -> chooseCity(city.id, isChosen) }
                                },
                                onClose = onGoHome
                            )
                        }
                    } else {
                        val isEditing = isEditingClocks && state.cities.isNotEmpty()
                        TitledPane(
                            title = stringResource(if (isEditing) R.string.edit_clocks else R.string.title_world),
                            actions = { ClockActions(isEditing, state.cities.isNotEmpty()) { isEditingClocks = it } }
                        ) { Clocks(state, isEditing, events) }
                    }

                    Tab.Timer -> {
                        val isNew = isAddingTimer || state.timers.isEmpty()
                        TitledPane(stringResource(if (isAddingTimer) R.string.new_timer else R.string.tab_timer)) {
                            if (isNew) {
                                NewTimer(onStart = { duration, preset ->
                                    events.startTimer(duration, preset)
                                    isAddingTimer = false
                                })
                            } else {
                                TimerScreen(state.timers, events.onChange, events.onRemoveTimer)
                            }
                        }
                    }

                    Tab.Stopwatch -> TitledPane(stringResource(R.string.title_stopwatch)) {
                        StopwatchScreen(state.stopwatch, events.onChange, events.onNeedNotifications)
                    }

                    Tab.Bedtime -> TitledPane(stringResource(R.string.tab_bedtime)) { Sleep(state, events) }

                    null -> Pane {
                        SettingsScreen(
                            look = state.look,
                            color = state.color,
                            matchIcon = state.matchIcon,
                            defaultAlert = state.defaultAlert,
                            onChange = events.onChange,
                            onBack = onGoHome
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).widthIn(max = 420.dp)) { snackbarHost() }
        }
    }
}

/** The way in and out of the editing of the clocks. */
@Composable
internal fun ClockActions(isEditing: Boolean, hasClocks: Boolean, onEdit: (Boolean) -> Unit) {
    if (isEditing) {
        Button(onClick = { onEdit(false) }) { Text(stringResource(R.string.done)) }
    } else if (hasClocks) {
        IconButton(onClick = { onEdit(true) }) {
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_clocks))
        }
    }
}
