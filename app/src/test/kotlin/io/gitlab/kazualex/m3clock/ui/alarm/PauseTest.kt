// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PauseTest {
    @get:Rule
    val rule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val zone = ZoneId.systemDefault()
    private val work = Alarm(1, 6, 45, "Work", days = DayOfWeek.entries.toSet())
    private val start = work.pauseStart(now, zone)

    private fun app(pausedUntil: LocalDate? = null) =
        AppRobot(rule, AppState().saveAlarm(work.copy(pausedUntil = pausedUntil), now, zone))

    private fun open(app: AppRobot) {
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.button("Pause alarm").assertExists()
    }

    @Test
    fun alarmTurnedOff_canBePausedInstead() {
        val app = app()
        rule.onNode(isToggleable()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertFalse(app.state.alarms.single().enabled)

        app.click("Pause instead")
        rule.onNodeWithText("7 days").assertIsDisplayed()
        rule.onNodeWithText("7 alarms skipped").assertIsDisplayed()
        app.button("Resume now").assertDoesNotExist()
        app.click("One day more")
        app.click("Pause")

        val alarm = app.state.alarms.single()
        assertTrue(alarm.enabled)
        assertEquals(start.plusDays(8), alarm.pausedUntil)
        rule.onNode(hasText("Paused. Rings again", substring = true)).assertExists()
        rule.onNode(isToggleable()).assertDoesNotExist()
        rule.onNode(hasText("Back", substring = true)).assertIsDisplayed()
    }

    @Test
    fun alarmThatRingsOnce_isOnlyTurnedOff() {
        val app = AppRobot(rule, AppState().saveAlarm(work.copy(days = emptySet()), now, zone))
        rule.onNode(isToggleable()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.button("Pause instead").assertDoesNotExist()
    }

    @Test
    fun pausedAlarm_isResumedFromTheList() {
        val app = app(pausedUntil = start.plusDays(5))
        app.click("Resume Work")
        assertNull(app.state.alarms.single().pausedUntil)
        rule.onNode(isToggleable()).assertIsDisplayed()
        rule.onNode(hasText("Alarm set for", substring = true)).assertExists()
    }

    @Test
    fun editor_pausesOnlyOnceSaved() {
        val app = app()
        open(app)
        app.scrollAndClick("Pause alarm")
        repeat(6) { app.click("One day less") }
        app.button("One day less").assertIsNotEnabled()
        rule.onNodeWithText("1 alarm skipped").assertExists()
        // Not the one of the editor, under the sheet.
        rule.onNode(hasText("Pause") and !hasContentDescription("Pause alarm")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertNull(app.state.alarms.single().pausedUntil)

        app.click("Save")
        assertEquals(start.plusDays(1), app.state.alarms.single().pausedUntil)
    }

    @Test
    fun editor_resumesOnceSaved() {
        val app = app(pausedUntil = start.plusDays(5))
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNode(hasText("Preview")).assertExists()
        rule.onNode(hasContentDescription("Pause alarm, Back", substring = true)).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("5 days").assertExists()
        app.click("Resume now")
        app.click("Save")
        assertNull(app.state.alarms.single().pausedUntil)
    }

    @Test
    fun alarmWithoutDays_cannotBePaused() {
        val app = AppRobot(rule, AppState(listOf(work.copy(days = setOf(DayOfWeek.MONDAY)))))
        open(app)
        app.scrollAndClick("Monday")
        app.button("Pause alarm").assertDoesNotExist()
        app.button("Preview alarm").assertExists()
    }
}
