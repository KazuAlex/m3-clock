// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import io.gitlab.kazualex.m3clock.ui.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletNavigationTest {
    @get:Rule
    val rule = createComposeRule()

    private fun railItem(text: String) = rule.onNode(isTab and hasText(text))

    @Test
    fun rail_opensTheTabsAndTheSettings() {
        val app = AppRobot(rule, window = WIDE)
        Tab.entries.reversed().forEach { tab ->
            railItem(app.string(tab.label)).performClick().assertIsSelected()

            rule.onAllNodes(isTab and isSelected()).assertCountEquals(1)
            rule.onAllNodes(hasText(app.string(tab.title)) and !hasClickAction())[0].assertIsDisplayed()
        }
        railItem("Settings").performClick().assertIsSelected()
        rule.onAllNodes(isTab and hasText("Alarm") and isSelected()).assertCountEquals(0)
        railItem("Alarm").performClick().assertIsSelected()
        railItem("Settings").assertIsDisplayed()
    }

    @Test
    fun rail_remainsNextToEveryPage() {
        val app = AppRobot(rule, AppState(cities = listOf("Paris FR")), window = TALL)
        app.click("Add")
        app.click("Alarm")
        railItem("Alarm").assertIsSelected()

        app.click("World")
        app.click(R.string.add_city)
        railItem("World").assertIsSelected()

        app.click("Settings")
        railItem("Settings").assertIsSelected()
    }

    @Test
    fun rail_fitsOnASmallTablet() {
        AppRobot(rule, window = DpSize(960.dp, 600.dp))
        railItem("Settings").assertIsDisplayed()
        assert(railItem("Bedtime") isAbove railItem("Settings"))
    }
}
