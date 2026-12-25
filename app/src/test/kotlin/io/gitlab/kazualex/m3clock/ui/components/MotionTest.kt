// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MotionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pageThatLeaves_isStillShownButIgnoresTouches() {
        var page by mutableStateOf("Save")
        var clicks = 0
        rule.setContent {
            AnimatedPages(page, Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize(), if (it == "Save") Alignment.TopStart else Alignment.BottomEnd) {
                    if (it == "Save") Button(onClick = { clicks++ }) { Text(it) } else Text(it)
                }
            }
        }
        rule.onNodeWithText("Save").performClick()
        assertEquals(1, clicks)

        rule.mainClock.autoAdvance = false
        page = "Home"
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithText("Save").assertIsDisplayed().performClick()
        rule.mainClock.advanceTimeBy(32)
        assertEquals("a second tap does nothing", 1, clicks)

        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Save").assertDoesNotExist()
        rule.onNodeWithText("Home").assertIsDisplayed()
    }
}
