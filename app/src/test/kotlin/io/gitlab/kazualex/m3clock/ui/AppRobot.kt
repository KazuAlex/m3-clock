// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.gitlab.kazualex.m3clock.model.AppState
import java.time.ZoneId

/** Shows the whole app over a state kept in memory. */
class AppRobot(private val rule: ComposeContentTestRule, initial: AppState = AppState()) {
    val context: Context = ApplicationProvider.getApplicationContext()
    var state by mutableStateOf(initial)
        private set

    init {
        rule.setContent {
            M3ClockApp(state, onChange = { change ->
                state =
                    state.change(System.currentTimeMillis(), ZoneId.systemDefault())
            })
        }
        // Past the launch screen.
        rule.mainClock.advanceTimeBy(2_000)
    }

    fun string(id: Int, vararg values: Any) = context.getString(id, *values)

    fun button(text: String) = rule.onNode((hasText(text) or hasContentDescription(text)) and hasClickAction())

    fun click(text: String) {
        button(text).performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    fun scrollAndClick(text: String) {
        button(text).performScrollTo()
        click(text)
    }

    fun click(id: Int) = click(string(id))

    fun node(matcher: SemanticsMatcher) = rule.onNode(matcher)
}
