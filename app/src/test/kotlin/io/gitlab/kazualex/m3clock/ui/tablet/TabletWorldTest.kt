// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletWorldTest {
    @get:Rule
    val rule = createComposeRule()

    private val field get() = rule.onNode(hasSetTextAction())

    private fun clock(name: String) = rule.onNode(hasText(name) and !isToggleable())

    private fun choice(name: String) = rule.onNode(hasText(name) and isToggleable())

    private fun waitForChoice(name: String) = rule.waitUntil(5_000) {
        rule.mainClock.advanceTimeByFrame()
        rule.onAllNodes(hasText(name) and isToggleable()).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun wideTablet_addsCitiesNextToTheClocks() {
        val app = AppRobot(rule, AppState(cities = listOf("Tokyo JP", "Dakar SN")), WIDE)
        app.click(R.string.tab_world)
        assertTrue(clock("Tokyo") isLeftOf clock("Dakar"))
        rule.onNode(hasText("Done")).assertDoesNotExist()

        field.performTextInput("franc")
        waitForChoice("Paris")
        assertTrue(clock("Dakar") isLeftOf choice("Paris"))
        app.click("Paris")
        assertEquals(listOf("Tokyo JP", "Dakar SN", "Paris FR"), app.state.cities)
        clock("Paris").assertIsDisplayed()
    }

    @Test
    fun wideTablet_withoutClocks_showsWhereToSearch() {
        val app = AppRobot(rule, AppState(cities = emptyList()), WIDE)
        app.click(R.string.tab_world)
        app.click(R.string.add_city)
        field.assertIsFocused()
    }

    @Test
    fun tallTablet_addsCitiesInPlaceOfTheClocks() {
        val app = AppRobot(rule, AppState(cities = listOf("Tokyo JP")), TALL)
        app.click(R.string.tab_world)
        field.assertDoesNotExist()
        app.click(R.string.add_city)
        rule.onNodeWithText("Local time").assertDoesNotExist()
        field.performTextInput("franc")

        // The search remains when the tablet turns.
        app.resize(WIDE)
        rule.onNode(hasSetTextAction() and hasText("franc")).assertExists()
        app.resize(TALL)
        waitForChoice("Paris")
        app.click("Paris")
        app.click(R.string.done)
        clock("Paris").assertIsDisplayed()
    }

    @Test
    fun clocks_areEditedInTheirPane() {
        val app = AppRobot(rule, AppState(cities = listOf("Tokyo JP", "Dakar SN")), WIDE)
        app.click(R.string.tab_world)
        app.click(R.string.edit_clocks)
        app.click(app.string(R.string.remove_city, "Dakar"))
        app.click(R.string.done)
        assertEquals(listOf("Tokyo JP"), app.state.cities)
        field.assertIsDisplayed()
    }
}
