// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.remember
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
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.Screen
import io.gitlab.kazualex.m3clock.ui.Sleep
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.ui.components.AddMenu
import io.gitlab.kazualex.m3clock.ui.components.AddMenuState
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.opens
import io.gitlab.kazualex.m3clock.ui.components.under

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

    val addMenu = remember { AddMenuState() }
    val isHome = place.screen == Screen.Home
    val addAction = when (place.shownTab) {
        Tab.Alarm -> AddAction(R.string.add, Modifier.opens(addMenu)) { addMenu.isOpen = true }
            .takeIf { isWide || isHome }

        Tab.World -> AddAction(R.string.add_city, onClick = events.onAddCity)
            .takeIf { !isWide && isHome && state.cities.isNotEmpty() }

        Tab.Timer -> AddAction(R.string.add_timer) { isAddingTimer = true }
            .takeIf { !isWide && !isAddingTimer && state.timers.isNotEmpty() }

        else -> null
    }

    val margins = WindowInsets(top = 24.dp, right = 16.dp, bottom = 16.dp)
    Row(
        Modifier
            .fillMaxSize()
            .under(addMenu)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).union(margins))
    ) {
        TabRail(place.shownTab, addAction, onSelect = ::select, onOpenSettings = events.onOpenSettings)
        Box(Modifier.weight(1f)) {
            AnimatedPages(place, Modifier.fillMaxSize(), contentKey = { it.shownTab }) { shown ->
                when (shown.shownTab) {
                    Tab.Alarm -> AlarmPanes(isWide, state, (shown.screen as? Screen.Edit)?.alarm, events, editor)

                    Tab.World -> WorldPanes(
                        isWide = isWide,
                        state = state,
                        isAdding = shown.screen == Screen.AddCity,
                        isEditing = isEditingClocks && state.cities.isNotEmpty(),
                        onEdit = { isEditingClocks = it },
                        events = events,
                        onCloseSearch = onGoHome
                    )

                    Tab.Timer -> TimerPanes(isWide, state, isAddingTimer, onCloseNew = {
                        isAddingTimer = false
                    }, events)

                    Tab.Stopwatch -> StopwatchPanes(isWide, state.stopwatch, events)

                    Tab.Bedtime -> Sleep(state, events)

                    null -> SettingsPanes(isWide, state, events.onChange)
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).widthIn(max = 420.dp).padding(bottom = 16.dp)) { snackbarHost() }
        }
    }
    AddMenu(addMenu, events.alarmChoices(state.defaultAlert), isBelow = true)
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
