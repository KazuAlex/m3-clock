// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.splash

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplashScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun splash_showsNameAndTaglineThenFinishesOnce() {
        var finished = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { M3ClockTheme { SplashScreen(onFinish = { finished++ }) } }

        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("M3 Clock").assertIsDisplayed()
        rule.onNodeWithText("Open source. Material design. Made for your time.").assertIsDisplayed()
        assertEquals(0, finished)

        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(1, finished)
    }
}
