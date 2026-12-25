// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.runtime.Composable
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.slideThrough

/**
 * On a tall tablet, goes from the panes of a tab to the page [opened][isOpen] in their place. On a wide one, that page
 * is always a pane: the content stays, and so does its state when the tablet turns with the page open.
 */
@Composable
internal fun <T> PanePages(isWide: Boolean, page: T, isOpen: (T) -> Boolean, content: @Composable (T) -> Unit) {
    AnimatedPages(
        page = page,
        transform = { _, to -> slideThrough(isOpen(to)) },
        contentKey = { isWide || isOpen(it) },
        content = content
    )
}
