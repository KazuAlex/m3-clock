// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** How the app uses its window, which can be smaller than the screen. */
enum class WindowLayout {
    Phone,

    /** A tablet held upright, or a large folding phone. */
    TallTablet,

    /** A tablet on its side, with room for two panes side by side. */
    WideTablet;

    val isTablet get() = this != Phone

    companion object {
        private val TABLET_SIDE = 600.dp
        private val WIDE_WIDTH = 840.dp

        /** A phone on its side is still a phone: it is not high enough for the panes. */
        fun of(window: DpSize) = when {
            minOf(window.width, window.height) < TABLET_SIDE -> Phone
            window.width > window.height && window.width >= WIDE_WIDTH -> WideTablet
            else -> TallTablet
        }
    }
}

@Composable
fun windowLayout() = WindowLayout.of(LocalWindowInfo.current.containerDpSize)
