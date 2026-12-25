// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.test.core.app.ApplicationProvider
import io.gitlab.kazualex.m3clock.model.AppState
import java.time.ZoneId

/** Shows the whole app over a state kept in memory, on the whole screen or in a [window] of this size. */
class AppRobot(private val rule: ComposeContentTestRule, initial: AppState = AppState(), window: DpSize? = null) {
    val context: Context = ApplicationProvider.getApplicationContext()
    var state by mutableStateOf(initial)
        private set

    private var window by mutableStateOf(window)

    init {
        rule.setContent {
            InWindow(this.window) {
                M3ClockApp(state, onChange = { change ->
                    state = state.change(System.currentTimeMillis(), ZoneId.systemDefault())
                })
            }
        }
        // Past the launch screen.
        rule.mainClock.advanceTimeBy(2_000)
    }

    /** As when the user turns a tablet, or folds a phone. */
    fun resize(window: DpSize) {
        this.window = window
        rule.mainClock.advanceTimeBy(1_000)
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

@Composable
internal fun InWindow(window: DpSize?, content: @Composable () -> Unit) {
    val real = LocalWindowInfo.current
    val info = remember(real, window) {
        object : WindowInfo by real {
            override val containerDpSize = window ?: real.containerDpSize
        }
    }
    CompositionLocalProvider(LocalWindowInfo provides info) {
        Box(if (window == null) Modifier else Modifier.size(window)) { content() }
    }
}
