// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WindowLayoutTest {
    private fun layoutOf(width: Int, height: Int) = WindowLayout.of(DpSize(width.dp, height.dp))

    @Test
    fun phones_keepTheirLayoutOnTheirSide() {
        assertEquals(WindowLayout.Phone, layoutOf(412, 915))
        assertEquals(WindowLayout.Phone, layoutOf(915, 412))
    }

    @Test
    fun tablets_dependOnHowTheyAreHeld() {
        assertEquals(WindowLayout.TallTablet, layoutOf(800, 1280))
        assertEquals(WindowLayout.WideTablet, layoutOf(1280, 800))
        assertEquals(WindowLayout.TallTablet, layoutOf(600, 960))
        assertEquals(WindowLayout.WideTablet, layoutOf(960, 600))
    }

    @Test
    fun unfoldedPhones_areTooNarrowForPanesSideBySide() {
        assertEquals(WindowLayout.TallTablet, layoutOf(780, 720))
    }

    @Test
    fun aTabletSharedWithAnotherApp_usesTheLayoutOfPhones() {
        assertEquals(WindowLayout.Phone, layoutOf(420, 800))
    }
}
