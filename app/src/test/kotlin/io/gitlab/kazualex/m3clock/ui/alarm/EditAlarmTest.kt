package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.activity.ComponentDialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.Snooze
import io.gitlab.kazualex.m3clock.ui.AppRobot
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class EditAlarmTest {
    @get:Rule
    val rule = createComposeRule()

    private val work = Alarm(1, 6, 45, "Work", enabled = false)

    @Test
    fun newAlarm_isSavedWithItsTimeDaysAndLabel() {
        val app = AppRobot(rule)
        app.click(R.string.add_alarm)
        app.click("18 hours")
        app.click("30 minutes")
        app.click("One minute more")
        rule.onNode(hasSetTextAction()).performTextInput("Gym ")
        app.scrollAndClick("Tuesday")
        app.click(R.string.save)

        val alarm = app.state.alarms.single()
        assertEquals(listOf(18, 31), listOf(alarm.hour, alarm.minute))
        assertEquals("Gym", alarm.label)
        assertEquals(setOf(DayOfWeek.TUESDAY), alarm.days)
        assertNotNull(alarm.nextAt)
        rule.onNodeWithText("18:31").assertIsDisplayed()
        rule.onNodeWithText("Tue").assertIsDisplayed()
    }

    @Test
    fun challengeAndSnooze_areSaved() {
        val app = AppRobot(rule, AppState(listOf(work)))
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.scrollAndClick("Challenge")
        app.click("Math")
        app.click("Hard")
        app.click("More sums")
        app.click(R.string.done)
        app.scrollAndClick("Snooze")
        app.click("5 min")
        app.click("No limit")
        app.click(R.string.done)
        rule.onNodeWithText("4 sums, hard").assertExists()
        rule.onNodeWithText("5 min, no limit").assertExists()
        app.click(R.string.save)

        val alarm = app.state.alarms.single()
        assertEquals(Challenge(ChallengeType.Math, MathLevel.Hard, sums = 4), alarm.challenge)
        assertEquals(Snooze(minutes = 5, maxTimes = null), alarm.snooze)
        assertTrue("saving turns the alarm on", alarm.enabled)
    }

    @Test
    fun qrChallengeWithoutACode_isGivenUp() {
        val app = AppRobot(rule, AppState(listOf(work)))
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.scrollAndClick("Challenge")
        app.click("QR code")
        app.button("Done").assertIsNotEnabled()
        rule.runOnUiThread {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        rule.mainClock.advanceTimeBy(1_000)
        app.click(R.string.save)

        assertEquals(Challenge(), app.state.alarms.single().challenge)
    }

    @Test
    fun alarm_isTurnedOnThenDeleted() {
        val app = AppRobot(rule, AppState(listOf(work)))
        rule.onNode(isToggleable()).performClick()
        assertNotNull(app.state.alarms.single().nextAt)
        rule.onNode(hasText("Alarm set for", substring = true)).assertExists()
        rule.onNode(isToggleable()).performClick()
        assertNull(app.state.alarms.single().nextAt)

        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.click(R.string.delete_alarm)
        assertEquals(emptyList<Alarm>(), app.state.alarms)
    }
}
