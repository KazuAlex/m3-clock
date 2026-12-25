// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.CountdownTimer.Phase
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimerScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun open(vararg timers: CountdownTimer) = AppRobot(rule, AppState(timers = timers.toList())).apply {
        click(R.string.tab_timer)
    }

    private val paused = CountdownTimer(id = 1, total = 300_000, left = 222_000)
    private val done = CountdownTimer(id = 2, Phase.Done, total = 240_000, preset = TimerPreset.Tea)

    @Test
    fun timer_startsFromTypedDigits() {
        val app = open()
        app.button("Start").assertIsNotEnabled()

        listOf("1", "3", "00", "Delete last digit").forEach(app::click)
        app.button("Start").assertIsEnabled()
        app.click(R.string.start)

        val timer = app.state.timers.single()
        assertEquals(Phase.Running, timer.phase)
        assertEquals(90_000, timer.total)
        rule.onNodeWithText("1m 30s timer").assertIsDisplayed()
    }

    @Test
    fun timer_startsFromAPresetThenPausesAndResets() {
        val app = open()
        app.click("Pasta 9 min")
        app.click(R.string.start)
        assertEquals(TimerPreset.Pasta, app.state.timers.single().preset)

        app.click(R.string.pause)
        assertEquals(Phase.Paused, app.state.timers.single().phase)
        app.click(R.string.add_minute)
        // A little less than a minute more: some time passed before the pause.
        assertTrue(app.state.timers.single().total in 599_000..600_000)

        app.click(R.string.reset)
        assertTrue(app.state.timers.single().isReset)
        rule.onNodeWithText("Pasta, 9m").assertIsDisplayed()
        rule.onNodeWithText("09:00").assertIsDisplayed()
        app.click(R.string.start)
        assertEquals(Phase.Running, app.state.timers.single().phase)
    }

    @Test
    fun singleTimer_isPausedAndResumedFromAnywhereOnIt() {
        val app = open(paused)
        rule.onNodeWithText("5m timer").assertIsDisplayed()
        rule.onNodeWithText("03:42").assertIsDisplayed()
        app.button("Resume").assertWidthIsAtLeast(380.dp).assertHeightIsAtLeast(350.dp).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.button("Pause").assertIsDisplayed()
    }

    @Test
    fun otherTimers_areAddedInFront() {
        val app = open(paused)
        app.click(R.string.add_timer)
        rule.onNodeWithText("New timer").assertIsDisplayed()
        app.click(R.string.back)
        rule.onNodeWithText("5m timer").assertIsDisplayed()

        app.click(R.string.add_timer)
        app.click("Tea 4 min")
        app.click(R.string.start)
        assertEquals(listOf(240_000L, 300_000L), app.state.timers.map { it.initial })
        rule.onNodeWithText("Tea, 4m").assertIsDisplayed()
        rule.onNodeWithText("5m timer").assertIsDisplayed()
    }

    @Test
    fun eachTimerOfTheList_hasItsOwnButtons() {
        val app = open(paused, done)
        app.button("Time's up").assertIsDisplayed()
        app.click(R.string.resume)
        assertEquals(listOf(Phase.Running, Phase.Done), app.state.timers.map { it.phase })
        app.click(R.string.restart)
        assertEquals(listOf(Phase.Running, Phase.Running), app.state.timers.map { it.phase })

        rule.onAllNodesWithContentDescription("Reset timer").onFirst().performClick()
        assertEquals(listOf(true, false), app.state.timers.map { it.isReset })
    }

    @Test
    fun removedTimer_canComeBack() {
        val app = open(paused, done)
        rule.onAllNodesWithContentDescription("Delete the timer").onFirst().performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(done), app.state.timers)

        app.click(R.string.undo)
        assertEquals(listOf(paused, done), app.state.timers)

        repeat(2) { rule.onAllNodesWithContentDescription("Delete the timer").onFirst().performClick() }
        rule.mainClock.advanceTimeBy(1_000)
        app.button("Start").assertIsNotEnabled()
        rule.onAllNodes(hasText("Add a timer") and hasClickAction()).assertCountEquals(0)
    }
}
