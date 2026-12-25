// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.changelog

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class WhatsNewTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val version = context.installedVersion().name

    @Test
    fun installation_showsNothingAndRemembersTheVersion() {
        val app = AppRobot(rule)
        app.node(hasText("What's new")).assertDoesNotExist()
        assertEquals(version, app.state.seenVersion)
    }

    @Test
    fun update_showsTheChangesOnce() {
        val app = AppRobot(rule, AppState(seenVersion = "0.0.1"))
        app.node(hasText("What's new")).assertIsDisplayed()
        app.node(hasText("Version 0.1.0")).performScrollTo().assertIsDisplayed()
        assertEquals("not before it is closed", "0.0.1", app.state.seenVersion)

        app.scrollAndClick(app.string(R.string.done))
        app.node(hasText("What's new")).assertDoesNotExist()
        assertEquals(version, app.state.seenVersion)
    }

    @Test
    fun about_opensEveryVersion() {
        val app = AppRobot(rule)
        app.click(R.string.settings)
        app.scrollAndClick(app.string(R.string.app_name))
        app.scrollAndClick(app.string(R.string.whats_new))
        app.node(hasText("Version 0.1.0")).performScrollTo().assertIsDisplayed()
        app.node(hasText("December 23, 2026")).assertIsDisplayed()

        app.click(R.string.back)
        app.node(hasText(app.string(R.string.source_code))).assertIsDisplayed()
    }

    @Test
    fun installedVersion_knowsAnUpdate() {
        assertFalse(context.installedVersion().isUpdate)
        val info = shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName)
        info.lastUpdateTime = info.firstInstallTime + 1
        assertTrue(context.installedVersion().isUpdate)
    }
}
