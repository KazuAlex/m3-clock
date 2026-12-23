package io.gitlab.kazualex.m3clock.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() {
        rule.setContent { M3ClockTheme { HomeScreen() } }
    }

    @Test
    fun tabs_followTheDesignOrder() {
        val labels = rule.onAllNodes(isTab)
            .fetchSemanticsNodes()
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") }

        assertEquals(listOf("Alarm", "World", "Timer", "Stopwatch", "Bedtime"), labels)
    }

    @Test
    fun clickingATab_selectsOnlyThatTabAndShowsItsTitle() {
        // From last to first, so that every click changes the tab.
        Tab.entries.reversed().forEach { tab ->
            rule.onNode(isTab and hasText(context.getString(tab.label))).performClick().assertIsSelected()

            rule.onAllNodes(isTab and isSelected()).assertCountEquals(1)
            rule.onNode(hasText(context.getString(tab.title)) and !hasClickAction()).assertIsDisplayed()
        }
    }

    private companion object {
        val isTab = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
    }
}
