// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import io.gitlab.kazualex.m3clock.ui.tablet.TABLET
import io.gitlab.kazualex.m3clock.ui.tablet.TALL
import io.gitlab.kazualex.m3clock.ui.tablet.WIDE
import io.gitlab.kazualex.m3clock.ui.tablet.isAbove
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ReminderTest {
    @get:Rule
    val rule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now()

    private fun reminder(label: String, inDays: Long) = Alarm(hour = 9, label = label, date = today.plusDays(inDays))

    private fun stateOf(vararg alarms: Alarm) = alarms.fold(AppState()) { state, alarm ->
        state.saveAlarm(alarm, now, zone)
    }

    @Test
    fun newReminder_ringsTomorrowUnlessAnotherDayIsPicked() {
        val app = AppRobot(rule)
        app.click(R.string.add)
        app.click(R.string.reminder)
        rule.onNodeWithText("New reminder").assertIsDisplayed()
        app.button("Tomorrow").assertIsSelected()
        app.button("Monday").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).performTextInput("Dentist")

        app.scrollAndClick("Pick a date")
        rule.onNodeWithText("Rings once, at 09:00").assertIsDisplayed()
        rule.onNodeWithText("Rings tomorrow at 09:00").assertIsDisplayed()
        app.click(R.string.done)
        app.click(R.string.save)

        val saved = app.state.alarms.single()
        assertEquals("Dentist", saved.label)
        assertEquals(today.plusDays(1), saved.date)
        assertTrue(saved.enabled)
        rule.onNodeWithText("Reminders").assertIsDisplayed()
        rule.onNodeWithText("Dentist").assertIsDisplayed()
        rule.onNodeWithText("Reminder set for tomorrow at 09:00").assertExists()
    }

    @Test
    fun firstReminder_isShownAboveTheAlarmsAlreadyOnTheScreen() {
        var state by mutableStateOf(stateOf(*(1..12).map { Alarm(hour = it, label = "Alarm $it") }.toTypedArray()))
        rule.setContent {
            M3ClockTheme {
                AlarmScreen(
                    state = state,
                    missingPermission = null,
                    onFixPermission = {},
                    onEdit = {},
                    onEnable = { _, _ -> },
                    onSkip = {},
                    onDismissSnooze = {}
                )
            }
        }
        rule.onNodeWithText("Alarm 1").assertIsDisplayed()
        state = state.saveAlarm(reminder("Dentist", inDays = 1), now, zone)
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Dentist").assertIsDisplayed()
    }

    @Test
    fun reminderOfThePast_cannotBeSaved() {
        val past = reminder("Dentist", inDays = -1).copy(id = 1, enabled = false)
        val app = AppRobot(rule, AppState(listOf(past)))
        // Turning it on asks for another day.
        rule.onNode(isToggleable()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertFalse(app.state.alarms.single().enabled)
        rule.onNodeWithText("This time has already passed. Pick a later one.").assertExists()
        app.button("Save").assertIsNotEnabled()

        app.scrollAndClick("Tomorrow")
        app.button("Save").assertIsEnabled()
        app.click(R.string.save)
        assertEquals(today.plusDays(1), app.state.alarms.single().date)
    }

    @Test
    fun reminder_isDeleted() {
        val app = AppRobot(rule, stateOf(reminder("Dentist", inDays = 3)))
        app.click("Dentist")
        rule.onNodeWithText("Edit reminder").assertIsDisplayed()
        app.click("Delete reminder")
        assertTrue(app.state.alarms.isEmpty())
        rule.onNodeWithText("Reminder deleted").assertExists()
    }

    @Test
    fun onlyTheNextReminders_areShownWhenThereAreMany() {
        val app = AppRobot(rule, stateOf(*(1..5).map { reminder("Day $it", it.toLong()) }.toTypedArray()))
        rule.onNodeWithText("Day 3").assertExists()
        rule.onNodeWithText("Day 4").assertDoesNotExist()
        app.click("Show all 5")
        rule.onNodeWithText("Day 5").assertExists()
    }

    @Test
    fun menu_isClosedWithoutAddingAnything() {
        val app = AppRobot(rule)
        app.click(R.string.add)
        app.click(R.string.cancel)
        app.button("Reminder").assertDoesNotExist()
        app.button("Add").assertIsDisplayed()
        assertTrue(app.state.alarms.isEmpty())
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_goesFromANewAlarmToANewReminder() {
        val app = AppRobot(rule, stateOf(reminder("Dentist", inDays = 3), Alarm(label = "Work")), WIDE)
        assertTrue(app.button("Dentist") isAbove app.button("Work"))
        app.click(R.string.add)
        assertTrue(app.button("Cancel") isAbove app.button("Alarm"))
        app.click(R.string.tab_alarm)
        rule.onNodeWithText("New alarm").assertIsDisplayed()

        app.click(R.string.add)
        app.click(R.string.reminder)
        rule.onNodeWithText("New reminder").assertIsDisplayed()
        app.resize(TALL)
        rule.onNode(hasText("Tomorrow")).assertIsSelected()
    }
}
