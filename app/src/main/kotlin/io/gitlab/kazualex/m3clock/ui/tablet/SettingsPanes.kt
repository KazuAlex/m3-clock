// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.OptionRow
import io.gitlab.kazualex.m3clock.ui.components.PageTopBar
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.settings.AboutRow
import io.gitlab.kazualex.m3clock.ui.settings.AboutScreen
import io.gitlab.kazualex.m3clock.ui.settings.DefaultSoundRow
import io.gitlab.kazualex.m3clock.ui.settings.LanguageRow
import io.gitlab.kazualex.m3clock.ui.settings.LookSettings
import io.gitlab.kazualex.m3clock.ui.settings.MatchIconRow
import io.gitlab.kazualex.m3clock.ui.sound.AlertScreen

private enum class SettingsDetail { Look, Sound, About }

/** The list of the settings, with one of them next to it. On a tall tablet, only the look is under the list. */
@Composable
internal fun SettingsPanes(isWide: Boolean, state: AppState, onChange: (StateChange) -> Unit) {
    var detail by rememberSaveable { mutableStateOf(SettingsDetail.Look) }
    PanePages(isWide, detail, isOpen = { it != SettingsDetail.Look }) { shown ->
        TwoPanes(
            isWide = isWide,
            sideSize = if (isWide) 400.dp else null,
            isSideFirst = true,
            side = if (isWide || shown == SettingsDetail.Look) {
                { SettingsList(isWide, state, shown, onOpen = { detail = it }) }
            } else {
                null
            },
            main = {
                AnimatedPages(shown) {
                    when (it) {
                        SettingsDetail.Look -> LookPane(state, onChange)

                        SettingsDetail.Sound -> Pane {
                            AlertScreen(
                                title = stringResource(R.string.default_sound),
                                alert = state.defaultAlert,
                                onChange = { alert -> onChange { _, _ -> copy(defaultAlert = alert) } },
                                onClose = { detail = SettingsDetail.Look }
                            )
                        }

                        SettingsDetail.About -> Pane { AboutScreen(onClose = { detail = SettingsDetail.Look }) }
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsList(isWide: Boolean, state: AppState, shown: SettingsDetail, onOpen: (SettingsDetail) -> Unit) {
    Pane {
        Column {
            PageTopBar(stringResource(R.string.settings))
            Column(
                modifier = Modifier
                    .weight(1f, fill = isWide)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val rows = if (isWide) 3 else 2
                    if (isWide) {
                        OptionRow(
                            icon = R.drawable.ic_palette,
                            title = stringResource(R.string.appearance),
                            subtitle = stringResource(state.look.nameRes) + ", " + stringResource(state.color.nameRes),
                            shape = groupShape(0, rows),
                            modifier = Modifier
                                .background(rowColor(shown == SettingsDetail.Look))
                                .clickable { onOpen(SettingsDetail.Look) }
                        )
                    }
                    DefaultSoundRow(
                        alert = state.defaultAlert,
                        shape = groupShape(rows - 2, rows),
                        color = rowColor(shown == SettingsDetail.Sound),
                        onOpen = { onOpen(SettingsDetail.Sound) }
                    )
                    LanguageRow(groupShape(rows - 1, rows))
                }
                Spacer(Modifier.height(16.dp))
                AboutRow(
                    onOpen = { onOpen(SettingsDetail.About) },
                    color = rowColor(shown == SettingsDetail.About)
                )
            }
        }
    }
}

@Composable
private fun rowColor(isSelected: Boolean) =
    MaterialTheme.colorScheme.run { if (isSelected) secondaryContainer else surfaceContainer }

@Composable
private fun LookPane(state: AppState, onChange: (StateChange) -> Unit) {
    TitledPane(stringResource(R.string.appearance)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            LookSettings(state.look, state.color, onChange)
            MatchIconRow(state.matchIcon, onChange, groupShape(0, 1))
        }
    }
}
