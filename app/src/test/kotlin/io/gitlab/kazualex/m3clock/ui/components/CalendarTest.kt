// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 21)
    private var picked by mutableStateOf(today.plusDays(7))

    private fun node(description: String) = rule.onNode(hasContentDescription(description))

    @Test
    fun daysArePickedFromOneMonthToTheNext() {
        rule.setContent {
            M3ClockTheme {
                CalendarCard(picked, { picked = it }, today, today.plusDays(1)..today.plusDays(20), bandStart = today)
            }
        }
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        node("Monday, December 28, 2026").assertIsSelected()
        node("Monday, December 21, 2026").assertIsNotEnabled()
        node("Tuesday, December 22, 2026").assertIsEnabled()
        node("Previous month").assertIsNotEnabled()

        node("Next month").performClick()
        node("Next month").assertIsNotEnabled()
        node("Monday, January 11, 2027").assertIsNotEnabled()
        node("Sunday, January 10, 2027").performClick()
        assertEquals(today.plusDays(20), picked)

        picked = today.plusDays(2)
        rule.onNodeWithText("December 2026").assertIsDisplayed()
    }
}
