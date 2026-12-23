// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.system.FakePhoneSounds
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real activity, from launch to the tabs. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSplashToFinish() {
        // The activity still copies sounds after the test, when the simulated phone has closed its own list.
        FakePhoneSounds.install()
        // The launch screen appears once the saved state is read.
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText(string(R.string.app_tagline)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.advanceTimeBy(2_000)
    }

    private fun string(id: Int) = rule.activity.getString(id)

    private fun tab(label: Int) = rule.onNode(hasText(string(label)) and hasClickAction())

    @Test
    fun launch_opensOnTheAlarmTab() {
        tab(R.string.tab_alarm).assertIsSelected()
        rule.onNodeWithText(string(R.string.app_tagline)).assertDoesNotExist()
    }

    @Test
    fun rotation_keepsTheCurrentTab() {
        tab(R.string.tab_timer).performClick()

        rule.activityRule.scenario.recreate()

        tab(R.string.tab_timer).assertIsSelected()
        rule.onNodeWithText(string(R.string.start)).assertIsDisplayed()
    }

    @Test
    fun back_returnsToAlarmThenLeavesTheApp() {
        tab(R.string.tab_bedtime).performClick().assertIsSelected()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        tab(R.string.tab_alarm).assertIsSelected()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue(rule.activity.isFinishing)
    }
}
