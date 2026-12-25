// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletAlarmTest {
    @get:Rule
    val rule = createComposeRule()

    private val state = AppState(
        listOf(
            Alarm(1, 6, 45, "Work", nextAt = System.currentTimeMillis() + 30_000_000),
            Alarm(2, 9, 30, "Slow morning", enabled = false)
        )
    )
    private val card get() = rule.onNode(hasText("Slow morning") and hasClickAction() and !hasSetTextAction())
    private val label get() = rule.onNode(hasSetTextAction())
    private val nextAlarm get() = rule.onNode(hasText(", Work", substring = true))

    @Test
    fun wideTablet_showsTheNextAlarmThenTheEditorNextToTheList() {
        val app = AppRobot(rule, state, WIDE)
        assertTrue(card isLeftOf nextAlarm)

        app.click("Slow morning")
        nextAlarm.assertDoesNotExist()
        assertTrue(card isLeftOf label)

        app.click("Close without saving")
        nextAlarm.assertIsDisplayed()
    }

    @Test
    fun wideTablet_goesFromOneAlarmToTheOther() {
        val app = AppRobot(rule, state, WIDE)
        app.click("Slow morning")
        label.performTextReplacement("Forgotten")
        app.click("Work")
        rule.onNode(hasSetTextAction() and hasText("Work")).assertExists()

        app.click("Snooze")
        app.click("Save")
        assertFalse(app.state.alarms.first { it.id == 1 }.snooze.enabled)
        assertEquals("Slow morning", app.state.alarms.first { it.id == 2 }.label)
    }

    @Test
    fun tallTablet_showsTheNextAlarmAboveTheListAndTheEditorAlone() {
        val app = AppRobot(rule, state, TALL)
        assertTrue(nextAlarm isAbove card)
        assertTrue(app.button("Work") isLeftOf card)

        app.click("Slow morning")
        nextAlarm.assertDoesNotExist()
        card.assertDoesNotExist()
        label.assertIsDisplayed()
    }

    @Test
    fun editor_showsEveryDay() {
        listOf(WIDE, TALL, DpSize(960.dp, 600.dp), DpSize(600.dp, 960.dp)).forEach { window ->
            val app = robot(window)
            assertTrue("$window", app.button("Saturday") isLeftOf app.button("Sunday"))
        }
    }

    private var shared: AppRobot? = null

    private fun robot(window: DpSize) = shared?.also { it.resize(window) }
        ?: AppRobot(rule, state, window).also {
            shared = it
            it.click("Work")
        }

    @Test
    fun turningTheTablet_keepsWhatWasChanged() {
        val app = AppRobot(rule, state, WIDE)
        app.click("Slow morning")
        label.performTextReplacement("Sunday lunch")
        app.resize(TALL)
        app.resize(DpSize(412.dp, 915.dp))
        app.click("Save")
        assertEquals("Sunday lunch", app.state.alarms.first { it.id == 2 }.label)
    }

    @Test
    fun challenge_opensInADialog() {
        val app = AppRobot(rule, state, WIDE)
        app.click("Slow morning")
        app.click("Challenge")
        app.click("Math")
        app.click("Done")
        app.click("Save")
        assertEquals(ChallengeType.Math, app.state.alarms.first { it.id == 2 }.challenge.type)
    }
}
