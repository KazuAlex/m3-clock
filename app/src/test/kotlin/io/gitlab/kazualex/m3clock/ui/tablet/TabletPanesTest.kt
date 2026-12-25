// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletPanesTest {
    @get:Rule
    val rule = createComposeRule()

    private fun text(text: String) = rule.onNodeWithText(text)

    @Test
    fun laps_areNextToTheStopwatchOrBelow() {
        val app = AppRobot(rule, window = WIDE)
        app.click(R.string.tab_stopwatch)
        text("Start the stopwatch, then tap “Lap” to keep a time.").assertIsDisplayed()

        app.click(R.string.start)
        app.click(R.string.lap)
        assertTrue(app.button("Pause") isLeftOf text("Lap 1"))

        app.resize(TALL)
        assertTrue(app.button("Pause") isAbove text("Lap 1"))
    }

    @Test
    fun sleepSettings_areNextToTheNightOrBelow() {
        val app = AppRobot(rule, window = WIDE)
        app.click(R.string.tab_bedtime)
        assertTrue(text("8 h") isLeftOf app.button("Friday"))

        app.resize(TALL)
        assertTrue(text("8 h") isAbove app.button("Friday"))
        text(app.string(R.string.do_not_disturb)).assertIsDisplayed()

        val before = app.state.bedtime.wake
        app.click("Wake up 15 minutes later")
        assertEquals(before + 15, app.state.bedtime.wake)
    }

    @Test
    fun smallTablet_keepsTheNightAboveItsSettings() {
        val app = AppRobot(rule, window = DpSize(600.dp, 960.dp))
        app.click(R.string.tab_bedtime)
        text("8 h").assertIsDisplayed()
        assertTrue(text("8 h") isAbove app.button("Wake up 15 minutes later"))
    }

    @Test
    fun settings_openNextToTheirList() {
        val app = AppRobot(rule, window = WIDE)
        app.click(R.string.settings)
        app.click(R.string.theme_dark)
        app.click("Teal")
        assertEquals(Look.Dark, app.state.look)
        text("Dark, Teal").assertIsDisplayed()
        assertTrue(app.button("Language") isLeftOf app.button("Teal"))

        app.click(R.string.default_sound)
        app.scrollAndClick("Heartbeat")
        assertEquals(Buzz.Heartbeat, app.state.defaultAlert.buzz)
        app.click("M3 Clock")
        text(app.string(R.string.source_code)).assertIsDisplayed()
        app.click(R.string.appearance)
        app.button("Teal").assertIsSelected()
    }

    @Test
    fun tallTablet_showsTheLookUnderTheListOfSettings() {
        val app = AppRobot(rule, window = TALL)
        app.click(R.string.settings)
        assertTrue(app.button("Language") isAbove app.button("Teal"))

        app.click(R.string.default_sound)
        app.button("Language").assertDoesNotExist()
        app.click(R.string.back)
        app.button("Language").assertIsDisplayed()
    }
}
