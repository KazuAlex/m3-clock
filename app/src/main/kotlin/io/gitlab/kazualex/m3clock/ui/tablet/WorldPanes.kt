// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.Clocks
import io.gitlab.kazualex.m3clock.ui.HomeEvents
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes
import io.gitlab.kazualex.m3clock.ui.world.AddCityScreen

/** The clocks, with the search for cities always next to them on a wide tablet, or in their place on a tall one. */
@Composable
internal fun WorldPanes(
    isWide: Boolean,
    state: AppState,
    isAdding: Boolean,
    isEditing: Boolean,
    onEdit: (Boolean) -> Unit,
    events: HomeEvents,
    onCloseSearch: () -> Unit
) {
    val search = remember { FocusRequester() }
    PanePages(isWide, isAdding, isOpen = { it }) { shown ->
        val clocks = @Composable {
            TitledPane(
                title = stringResource(if (isEditing) R.string.edit_clocks else R.string.title_world),
                actions = { ClockActions(isEditing, state.cities.isNotEmpty(), onEdit) }
            ) {
                Clocks(state, isEditing, events, onAdd = { if (isWide) search.requestFocus() else events.onAddCity() })
            }
        }
        val cities = @Composable {
            Pane {
                AddCityScreen(
                    chosen = state.cities,
                    onChoose = { city, isChosen -> events.onChange { _, _ -> chooseCity(city.id, isChosen) } },
                    onClose = onCloseSearch.takeUnless { isWide },
                    focusRequester = search
                )
            }
        }
        TwoPanes(
            isWide = isWide,
            sideSize = 420.dp,
            isSideFirst = false,
            side = cities.takeIf { isWide || shown },
            main = clocks.takeIf { isWide || !shown }
        )
    }
}
