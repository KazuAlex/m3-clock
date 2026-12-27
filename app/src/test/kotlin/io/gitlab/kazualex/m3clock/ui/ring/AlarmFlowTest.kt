// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.MathSum
import io.gitlab.kazualex.m3clock.model.Snooze
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlarmFlowTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(alarm: Alarm, snoozedUntil: Long? = null, askedUntil: Long? = null) = rule.setContent {
        AlarmFlow(
            active = ActiveAlarm(alarm, ringingSince = 0, snoozedUntil = snoozedUntil, askedUntil = askedUntil),
            onSnooze = { events += "snooze" },
            onDismiss = { events += "dismiss" },
            onAwake = { events += "awake" },
            onClose = { events += "close" }
        )
    }

    private fun press(vararg keys: String) = keys.forEach { rule.onNodeWithText(it).performScrollTo().performClick() }

    private fun pressCheck() = rule.onNodeWithContentDescription("Check answer").performScrollTo().performClick()

    @Test
    fun withoutChallenge_oneTapDismisses() {
        show(Alarm(label = "Work"))
        rule.onNodeWithText("Work").assertIsDisplayed()
        press("Snooze 10 min", "Dismiss")
        assertEquals(listOf("snooze", "dismiss"), events)
    }

    @Test
    fun reminder_isToldFromAnAlarm() {
        show(Alarm(label = "Dentist", date = LocalDate.of(2026, 12, 28)))
        rule.onNodeWithText("Reminder, today").assertExists()
        rule.onNodeWithText("Dentist").assertExists()
    }

    @Test
    fun withoutSnooze_thereIsNoSnoozeButton() {
        show(Alarm(snooze = Snooze(enabled = false)))
        rule.onNodeWithText("Snooze", substring = true).assertDoesNotExist()
    }

    @Test
    fun math_dismissesOnlyAfterEveryRightAnswer() {
        val sums = mutableListOf(MathSum("2 + 3", 5), MathSum("12 + 30", 42))
        rule.setContent {
            MathScreen(MathLevel.Easy, count = 2, onSolve = { events += "solved" }, nextSum = { sums.removeAt(0) })
        }
        press("4")
        pressCheck()
        rule.onNodeWithText("Not quite. Try again.").assertExists()
        press("5")
        pressCheck()
        rule.onNodeWithText("2 of 2").assertExists()
        assertEquals(emptyList<String>(), events)

        press("4", "2")
        pressCheck()
        assertEquals(listOf("solved"), events)
    }

    @Test
    fun snoozedAlarm_goesStraightToItsChallenge() {
        show(Alarm(challenge = Challenge(ChallengeType.Math)), snoozedUntil = 1)
        rule.onNodeWithText("Do the math").assertIsDisplayed()
    }

    @Test
    fun stoppedAlarm_asksWhetherTheUserIsAwake() {
        show(Alarm(challenge = Challenge(ChallengeType.Math)), askedUntil = System.currentTimeMillis() + 30_000)
        rule.onNodeWithText("Are you awake?").assertIsDisplayed()
        rule.onNodeWithText("If you don't answer, the alarm snoozes for 10 min.").assertIsDisplayed()
        press("Snooze 10 min", "I'm up")
        assertEquals(listOf("snooze", "awake"), events)
    }

    @Test
    fun stoppedAlarmWithoutSnooze_warnsThatItRingsAgain() {
        show(Alarm(snooze = Snooze(enabled = false)), askedUntil = System.currentTimeMillis() + 30_000)
        rule.onNodeWithText("If you don't answer, the alarm rings again.").assertIsDisplayed()
        rule.onNodeWithText("Snooze", substring = true).assertDoesNotExist()
    }

    @Test
    fun qrCode_canBeReplacedBySums() {
        show(Alarm(challenge = Challenge(ChallengeType.Qr, qrCode = "soap")))
        press("Scan to dismiss")
        rule.onNodeWithText("Allow the camera").assertIsDisplayed()
        rule.onNodeWithText("Can't scan? Solve sums").performClick()
        rule.onNodeWithText("1 of 3").assertExists()
    }
}
