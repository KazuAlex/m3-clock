// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Bedtime
import io.gitlab.kazualex.m3clock.ui.bedtime.SleepRing
import io.gitlab.kazualex.m3clock.ui.components.Pane
import io.gitlab.kazualex.m3clock.ui.components.TitledPane
import io.gitlab.kazualex.m3clock.ui.components.TwoPanes

/** The night, with its [settings] on the right or below. */
@Composable
internal fun BedtimePanes(isWide: Boolean, bedtime: Bedtime, settings: @Composable ColumnScope.() -> Unit) {
    TwoPanes(
        isWide = isWide,
        sideSize = if (isWide) 440.dp else null,
        isSideFirst = false,
        side = {
            Pane {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
                ) { settings() }
            }
        },
        main = {
            TitledPane(stringResource(R.string.tab_bedtime)) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
                    contentAlignment = Alignment.Center
                ) { SleepRing(bedtime, maxScale = if (isWide) 2f else 2.1f) }
            }
        }
    )
}
