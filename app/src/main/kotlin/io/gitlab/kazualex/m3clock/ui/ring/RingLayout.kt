// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.ui.WindowLayout
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.tablet.FullScreen
import io.gitlab.kazualex.m3clock.ui.windowLayout

/** A title, a large drawing and buttons, on a phone or on a tablet. */
// Turning the tablet starts them again: what matters is kept by the screens.
@Suppress("ktlint:compose:content-slot-reused")
@Composable
internal fun RingLayout(
    title: @Composable (TextStyle) -> Unit,
    drawing: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit
) {
    val layout = windowLayout()
    if (layout.isTablet) {
        FullScreen(
            isWide = layout == WindowLayout.WideTablet,
            first = drawing,
            modifier = modifier,
            title = { title(MaterialTheme.typography.displayMedium) },
            second = buttons
        )
    } else {
        SpreadColumn(modifier.safeDrawingPadding()) {
            Box(Modifier.padding(top = 40.dp)) { title(MaterialTheme.typography.headlineLarge) }
            drawing(Modifier)
            buttons()
        }
    }
}
