package io.gitlab.kazualex.m3clock.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.CountdownTimer.Phase
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.model.ThemeColor
import io.gitlab.kazualex.m3clock.model.TimerPreset
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun tabs_followTheDesignOrder() {
        AppRobot(rule)
        val labels = rule.onAllNodes(isTab)
            .fetchSemanticsNodes()
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") }

        assertEquals(listOf("Alarm", "World", "Timer", "Stopwatch", "Bedtime"), labels)
    }

    @Test
    fun clickingATab_selectsOnlyThatTabAndShowsItsTitle() {
        val app = AppRobot(rule)
        // From last to first, so that every click changes the tab.
        Tab.entries.reversed().forEach { tab ->
            rule.onNode(isTab and hasText(app.string(tab.label))).performClick().assertIsSelected()

            rule.onAllNodes(isTab and isSelected()).assertCountEquals(1)
            rule.onAllNodes(hasText(app.string(tab.title)) and !hasClickAction())[0].assertIsDisplayed()
        }
    }

    @Test
    fun world_showsTheChosenCities() {
        val app = AppRobot(rule, AppState(cities = setOf(City.Tokyo)))
        app.click(R.string.tab_world)
        app.click(R.string.choose_cities)
        app.click(R.string.city_london)
        app.click(R.string.city_tokyo)
        app.click(R.string.done)

        assertEquals(setOf(City.London), app.state.cities)
        rule.onNodeWithText("London").assertIsDisplayed()
        rule.onNodeWithText("Tokyo").assertDoesNotExist()
    }

    @Test
    fun timer_startsFromTypedDigits() {
        val app = AppRobot(rule)
        app.click(R.string.tab_timer)
        app.button("Start").assertIsNotEnabled()

        listOf("1", "3", "00", "Delete last digit").forEach(app::click)
        app.button("Start").assertIsEnabled()
        app.click(R.string.start)

        assertEquals(Phase.Running, app.state.timer.phase)
        assertEquals(90_000, app.state.timer.total)
    }

    @Test
    fun timer_startsFromAPresetThenPausesAndResets() {
        val app = AppRobot(rule)
        app.click(R.string.tab_timer)
        app.click("Pasta 9 min")
        app.click(R.string.start)

        assertEquals(TimerPreset.Pasta, app.state.timer.preset)
        assertEquals(540_000, app.state.timer.total)

        app.click(R.string.pause)
        assertEquals(Phase.Paused, app.state.timer.phase)
        app.click(R.string.add_minute)
        // A little less than a minute more: some time passed before the pause.
        assertTrue(app.state.timer.total in 599_000..600_000)
        app.click(R.string.reset_timer)
        app.button("Start").assertIsDisplayed()
    }

    @Test
    fun stopwatch_countsLapsAndResets() {
        val app = AppRobot(rule)
        app.click(R.string.tab_stopwatch)
        app.click(R.string.start)
        assertTrue(app.state.stopwatch.isRunning)
        app.click(R.string.lap)
        rule.onNodeWithText("Lap 1").assertIsDisplayed()

        app.click(R.string.pause)
        app.click(R.string.reset_stopwatch)
        assertEquals(Stopwatch(), app.state.stopwatch)
    }

    @Test
    fun bedtime_changesByQuarters() {
        val app = AppRobot(rule)
        app.click(R.string.tab_bedtime)
        rule.onNodeWithText("8 h").assertIsDisplayed()

        app.scrollAndClick("Wake up 15 minutes later")
        app.scrollAndClick("Friday")
        app.scrollAndClick(app.string(R.string.bedtime_reminder))

        rule.onNodeWithText("8 h 15").assertExists()
        rule.onNodeWithText("07:00").assertExists()
        assertTrue(DayOfWeek.FRIDAY in app.state.bedtime.nights)
        assertTrue(app.state.bedtime.remindAt != null)
    }

    @Test
    fun settings_changeTheLook() {
        val app = AppRobot(rule)
        app.click(R.string.settings)
        app.click(R.string.theme_dark)
        app.scrollAndClick("Teal")

        assertEquals(Look.Dark, app.state.look)
        assertEquals(ThemeColor.Teal, app.state.color)
        app.button("Teal").assertIsSelected()

        app.click(R.string.back)
        app.button("Add alarm").assertIsDisplayed()
    }

    private companion object {
        val isTab = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
    }
}
