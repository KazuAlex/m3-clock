// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.world

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val PARIS = "Paris FR"
private const val TOKYO = "Tokyo JP"
private const val DAKAR = "Dakar SN"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class WorldTest {
    @get:Rule
    val rule = createComposeRule()

    private fun open(vararg cities: String) = AppRobot(rule, AppState(cities = cities.toList())).apply {
        click(R.string.tab_world)
    }

    /** The search runs in the background. */
    private fun waitFor(text: String) = rule.waitUntil(5_000) {
        rule.mainClock.advanceTimeByFrame()
        rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun cities_areSearchedAndAdded() {
        val app = open(TOKYO)
        app.click(R.string.add_city)
        rule.onNode(hasSetTextAction()).performTextInput("franc")
        waitFor("Paris")
        rule.onNode(hasText("Paris") and isToggleable()).assertIsOff()
        app.click("Paris")
        rule.onNode(hasText("Paris") and isToggleable()).assertIsOn()
        rule.onNodeWithText("2 clocks").assertIsDisplayed()

        app.click(R.string.done)
        assertEquals(listOf(TOKYO, PARIS), app.state.cities)
        rule.onNodeWithText("Paris").assertIsDisplayed()
    }

    /** The names must be those of cities on the screen. */
    private fun assertInOrder(vararg names: String) {
        val tops = names.map { rule.onNode(hasText(it) and isToggleable()).fetchSemanticsNode().positionInRoot.y }
        assertEquals(names.toList(), names.sortedBy { tops[names.indexOf(it)] })
    }

    @Test
    fun chosenCities_comeFirst() {
        val app = open(TOKYO, PARIS, DAKAR)
        app.click(R.string.add_city)
        waitFor("Aalborg")
        assertInOrder("Tokyo", "Paris", "Dakar", "Aalborg")

        app.click("Europe")
        rule.waitUntil(5_000) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodes(hasText("Tokyo")).fetchSemanticsNodes().isEmpty()
        }
        assertInOrder("Paris", "Aalborg")
    }

    @Test
    fun chosenCities_comeFirstInSearchResults() {
        val app = open(TOKYO, "Lyon FR")
        app.click(R.string.add_city)
        rule.onNode(hasSetTextAction()).performTextInput("franc")
        waitFor("Paris")
        assertInOrder("Lyon", "Paris")
        rule.onAllNodes(hasText("Tokyo")).assertCountEquals(0)
    }

    @Test
    fun tappedCity_staysInPlaceUntilTheSearchChanges() {
        val app = open(TOKYO)
        app.click(R.string.add_city)
        waitFor("Aalborg")
        app.click("Aberdeen")
        app.click("Tokyo")
        assertInOrder("Tokyo", "Aalborg", "Aberdeen")

        app.click("Europe")
        rule.waitUntil(5_000) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodes(hasText("Tokyo")).fetchSemanticsNodes().isEmpty()
        }
        assertInOrder("Aberdeen", "Aalborg")
    }

    @Test
    fun unknownCity_saysSo() {
        val app = open(TOKYO)
        app.click(R.string.add_city)
        waitFor("Aalborg")
        rule.onNode(hasSetTextAction()).performTextInput("qwerty")
        waitFor("No city found")
        app.click(R.string.clear)
        waitFor("Aalborg")
    }

    @Test
    fun removedCity_canBePutBack() {
        val app = open(PARIS, TOKYO, DAKAR)
        app.click(R.string.edit_clocks)
        app.click("Remove Tokyo")
        assertEquals(listOf(PARIS, DAKAR), app.state.cities)

        app.click(R.string.undo)
        assertEquals(listOf(PARIS, TOKYO, DAKAR), app.state.cities)
        app.click(R.string.done)
        app.button("Add a city").assertIsDisplayed()
    }

    @Test
    fun lastCityRemoved_offersToAddOne() {
        val app = open(TOKYO)
        app.click(R.string.edit_clocks)
        app.click("Remove Tokyo")
        rule.onNodeWithText("No clocks yet").assertIsDisplayed()
        app.button("Add a city").assertIsDisplayed()
    }

    @Test
    fun cities_areDraggedIntoAnotherOrder() {
        val app = open(PARIS, TOKYO, DAKAR)
        app.click(R.string.edit_clocks)
        val handle = rule.onNode(hasContentDescription("Move Paris"))
        handle.performTouchInput { down(center) }
        repeat(10) {
            handle.performTouchInput { moveBy(Offset(0f, 9.dp.toPx())) }
        }
        assertEquals("saved only once dropped", listOf(PARIS, TOKYO, DAKAR), app.state.cities)
        handle.performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(listOf(TOKYO, PARIS, DAKAR), app.state.cities)
    }

    @Test
    fun cities_areMovedWithoutDragging() {
        val app = open(PARIS, TOKYO)
        app.click(R.string.edit_clocks)
        val moves = rule.onNode(hasContentDescription("Move Tokyo")).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        rule.runOnIdle { moves.single { it.label == "Move up" }.action() }
        rule.waitForIdle()
        assertEquals(listOf(TOKYO, PARIS), app.state.cities)
    }
}
