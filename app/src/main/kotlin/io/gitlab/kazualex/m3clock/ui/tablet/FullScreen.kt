// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn

/**
 * The screens of a ringing alarm, which cover the whole tablet: [first] on the left and [second] on the right, or one
 * above the other. The [title] is above [second] on a wide tablet, and at the top on a tall one.
 *
 * What [first] draws should use the modifier it gets, to leave enough height to the rest.
 */
// Turning the tablet starts them again: what matters is kept by the screens.
@Suppress("ktlint:compose:content-slot-reused")
@Composable
internal fun FullScreen(
    isWide: Boolean,
    first: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    second: @Composable () -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f).padding(vertical = 24.dp), Alignment.Center) { first(Modifier) }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = COLUMN_WIDTH)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(48.dp)
                ) {
                    title?.invoke()
                    second()
                }
            }
        } else {
            SpreadColumn(Modifier.padding(vertical = 24.dp), Arrangement.SpaceEvenly) {
                title?.invoke()
                first(Modifier.heightIn(max = this@BoxWithConstraints.maxHeight / 2))
                Box(Modifier.widthIn(max = COLUMN_WIDTH)) { second() }
            }
        }
    }
}

internal val COLUMN_WIDTH = 440.dp
