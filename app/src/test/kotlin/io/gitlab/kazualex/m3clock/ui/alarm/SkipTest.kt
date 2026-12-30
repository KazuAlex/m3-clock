// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.ui.test.assertIsDisplayed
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
import io.gitlab.kazualex.m3clock.ui.tablet.TABLET
import io.gitlab.kazualex.m3clock.ui.tablet.WIDE
import java.time.DayOfWeek
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class SkipTest {
    @get:Rule
    val rule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val zone = ZoneId.systemDefault()
    private val work = Alarm(1, 6, 45, "Work", days = DayOfWeek.entries.toSet())

    /** The ring that a skip is for. */
    private val next = work.nextAfter(now, zone)!!
    private val saved = AppState().saveAlarm(work, now, zone)
    private val alarm get() = app.state.alarms.single()
    private lateinit var app: AppRobot

    private fun open(state: AppState = saved) {
        app = AppRobot(rule, state)
    }

    private fun skipFromTheList() {
        rule.onNode(hasContentDescription("Skip once: Work", substring = true)).performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    @Test
    fun alarmThatRepeats_isSkippedOnceFromTheList() {
        open()
        skipFromTheList()

        assertEquals(next, alarm.skippedAt)
        assertEquals(work.nextAfter(next, zone), alarm.nextAt)
        rule.onNode(hasText("Next one skipped. Rings again", substring = true)).assertExists()
        rule.onNode(hasText("Skips", substring = true) and hasText(", back", substring = true)).assertIsDisplayed()
        rule.onNode(isToggleable()).assertDoesNotExist()
        rule.onNodeWithText("Skip once").assertDoesNotExist()
    }

    @Test
    fun skip_isUndoneFromTheMessage() {
        open()
        skipFromTheList()
        // The card has the same button, with the name of the alarm.
        rule.onNode(hasText("Undo") and !hasContentDescription("Ring anyway: Work")).performClick()
        rule.mainClock.advanceTimeBy(1_000)

        assertNull(alarm.skippedAt)
        assertEquals(work.nextAfter(now, zone), alarm.nextAt)
        rule.onNode(isToggleable()).assertIsDisplayed()
    }

    @Test
    fun skippedAlarm_ringsAnywayFromItsCard() {
        open(saved.skipAlarm(1, now, zone))
        app.click("Ring anyway: Work")

        assertNull(alarm.skippedAt)
        assertNull(alarm.pausedUntil)
        rule.onNode(hasText("Alarm set for", substring = true)).assertExists()
        rule.onNodeWithText("Skip once").assertIsDisplayed()
    }

    @Test
    fun onlyAnAlarmThatRepeatsAndIsOn_canBeSkipped() {
        open(AppState().saveAlarm(work.copy(days = emptySet()), now, zone))
        rule.onNodeWithText("Skip once").assertDoesNotExist()
    }

    @Test
    fun alarmTurnedOff_canSkipOnlyTheNextRingInstead() {
        open()
        rule.onNode(isToggleable()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Skip once").assertDoesNotExist()

        app.click("Pause instead")
        app.click("Skip only the next one")
        assertTrue(alarm.enabled)
        assertEquals(next, alarm.skippedAt)
        rule.onNode(hasText("Next one skipped.", substring = true)).assertExists()

        // Undoing the skip does not turn the alarm off again.
        rule.onNode(hasText("Undo") and !hasContentDescription("Ring anyway: Work")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(alarm.enabled)
        assertNull(alarm.skippedAt)
    }

    @Test
    fun editor_skipsOnlyOnceSaved() {
        open()
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.scrollAndClick("Pause alarm")
        app.click("Skip only the next one")
        assertNull(alarm.skippedAt)
        rule.onNode(hasContentDescription("Pause alarm, Skips", substring = true)).assertIsDisplayed()

        app.click("Save")
        assertEquals(next, alarm.skippedAt)
        rule.onNode(hasText("Next one skipped.", substring = true)).assertExists()
    }

    @Test
    fun editor_changesASkipIntoAPauseOrEndsIt() {
        open(saved.skipAlarm(1, now, zone))
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNode(hasContentDescription("Pause alarm, Skips", substring = true)).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        // A skip is not a pause of one day to change: the sheet starts from the usual one.
        rule.onNodeWithText("7 days").assertExists()
        app.click("Resume now")
        app.click("Save")

        assertNull(alarm.skippedAt)
        assertFalse(alarm.isPausedAt(now, zone))
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_skipsFromTheListNextToTheNextAlarm() {
        app = AppRobot(rule, saved, WIDE)
        skipFromTheList()
        assertEquals(next, alarm.skippedAt)
        app.click("Ring anyway: Work")
        assertNull(alarm.skippedAt)
    }
}
