// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.MathSum
import io.gitlab.kazualex.m3clock.ui.InWindow
import io.gitlab.kazualex.m3clock.ui.ring.AlarmFlow
import io.gitlab.kazualex.m3clock.ui.ring.MathScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = TABLET)
class TabletRingTest {
    @get:Rule
    val rule = createComposeRule()

    private var window by mutableStateOf(WIDE)
    private val events = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) = rule.setContent { InWindow(window, content) }

    private fun show(active: ActiveAlarm) = show {
        AlarmFlow(
            active = active,
            onSnooze = { events += "snooze" },
            onDismiss = { events += "dismiss" },
            onAwake = { events += "awake" },
            onClose = {}
        )
    }

    private fun text(text: String) = rule.onNodeWithText(text)

    /** Without scrolling: someone who wakes up must see all of it. */
    private fun assertAllVisible(vararg texts: String) =
        listOf(WIDE, TALL, DpSize(960.dp, 600.dp), DpSize(600.dp, 960.dp)).forEach {
            window = it
            texts.forEach { text -> text(text).assertIsDisplayed() }
        }

    @Test
    fun ringingAlarm_fitsOnTheScreen() {
        show(ActiveAlarm(Alarm(label = "Work"), ringingSince = 0))
        assertAllVisible("Work", "Snooze 10 min", "Dismiss")
        text("Snooze 10 min").performClick()
        text("Dismiss").performClick()
        assertEquals(listOf("snooze", "dismiss"), events)
    }

    @Test
    fun question_fitsOnTheScreen() {
        show(ActiveAlarm(Alarm(), ringingSince = 0, askedUntil = System.currentTimeMillis() + 30_000))
        assertAllVisible("Are you awake?", "Snooze 10 min", "I'm up")
        text("I'm up").performClick()
        assertEquals(listOf("awake"), events)
    }

    @Test
    fun math_hasItsKeysNextToTheSumOrBelow() {
        show {
            MathScreen(MathLevel.Easy, count = 1, onSolve = { events += "solved" }, nextSum = { MathSum("2 + 3", 5) })
        }
        assertTrue(text("2 + 3") isLeftOf text("5"))
        text("5").performClick()

        // The answer remains when the tablet turns.
        window = TALL
        assertTrue(text("2 + 3") isAbove text("8"))
        rule.onNodeWithContentDescription("Check answer").performClick()
        assertEquals(listOf("solved"), events)
    }
}
