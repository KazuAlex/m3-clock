// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletTimerTest {
    @get:Rule
    val rule = createComposeRule()

    private val pasta = CountdownTimer(id = 1, total = 300_000, left = 222_000, preset = TimerPreset.Pasta)
    private val tea = CountdownTimer(id = 2, total = 240_000, left = 100_000, preset = TimerPreset.Tea)

    private fun open(vararg timers: CountdownTimer) = AppRobot(rule, AppState(timers = timers.toList()), WIDE).apply {
        click(R.string.tab_timer)
    }

    @Test
    fun wideTablet_startsSeveralTimersInARow() {
        val app = open()
        rule.onNodeWithText("No timer yet").assertIsDisplayed()

        listOf("5", "3").forEach { minutes ->
            app.click(minutes)
            app.click("00")
            app.button("Start").performClick()
            rule.mainClock.advanceTimeBy(1_000)
        }
        assertEquals(setOf(300_000L, 180_000L), app.state.timers.map { it.total }.toSet())
        rule.onNodeWithText("No timer yet").assertDoesNotExist()
        // The keypad is empty again.
        app.button("Start").assertIsNotEnabled()
    }

    @Test
    fun timers_areSideBySide() {
        val app = open(pasta, tea)
        val left = rule.onNode(hasText("03:42", substring = true))
        val right = rule.onNode(hasText("01:40", substring = true))
        assertTrue(left isLeftOf right)

        rule.onAllNodesWithContentDescription(app.string(R.string.delete_timer))[0].performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(tea), app.state.timers)
        app.click(R.string.reset)
        assertEquals(240_000, app.state.timers.single().left)
    }

    @Test
    fun smallTablet_showsTheButtonUnderTheKeys() {
        val app = open(pasta)
        val height = 600.dp
        app.resize(DpSize(960.dp, height))
        assertTrue(app.button("Start").getUnclippedBoundsInRoot().bottom <= height)
    }

    @Test
    fun tallTablet_showsTheKeypadInPlaceOfTheTimers() {
        val app = open(pasta)
        app.resize(TALL)
        rule.onNodeWithText("New timer").assertDoesNotExist()
        app.click(R.string.add_timer)
        rule.onNodeWithText("New timer").assertIsDisplayed().assertHasNoClickAction()

        app.click(R.string.back)
        rule.onNodeWithText("03:42").assertIsDisplayed()
    }
}
