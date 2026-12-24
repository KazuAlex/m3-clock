// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.settings

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.AppRobot
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AboutScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun openAbout() = AppRobot(rule).apply {
        click(R.string.settings)
        scrollAndClick(string(R.string.app_name))
    }

    @Test
    fun links_openInTheBrowser() {
        val app = openAbout()
        app.scrollAndClick(app.string(R.string.source_code))
        app.scrollAndClick(app.string(R.string.credit_cities))

        val opened = generateSequence { shadowOf(context as Application).nextStartedActivity }
            .filter { it.action == Intent.ACTION_VIEW }
            .map { it.dataString }
            .toList()
        // The last one opened comes first.
        assertEquals(listOf("https://www.geonames.org", "https://gitlab.com/KazuAlex/m3-clock"), opened)
    }

    @Test
    fun license_opensInTheAppAndBackReturnsToAbout() {
        val app = openAbout()
        app.scrollAndClick(app.string(R.string.license))
        app.node(hasText("GNU AFFERO GENERAL PUBLIC LICENSE", substring = true)).assertIsDisplayed()

        app.click(R.string.back)
        app.node(hasText("ZXing")).performScrollTo().assertIsDisplayed()
        app.click(R.string.back)
        app.node(hasText(app.string(R.string.main_color))).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun unicodeLicense_isInTheApp() {
        val app = openAbout()
        app.scrollAndClick("Unicode CLDR, Unicode License v3")
        app.node(hasText("COPYRIGHT AND PERMISSION NOTICE")).assertIsDisplayed()
    }

    @Test
    fun licenseInTheApp_isTheOneOfTheProject() {
        val inApp = context.resources.openRawResource(R.raw.license_agpl).bufferedReader().readText()
        assertEquals(File("../LICENSE").readText(), inApp)
    }

    @Test
    fun paragraphs_loseTheirLineBreaks() = assertEquals(
        listOf("A title", "One long sentence.", "* An item"),
        paragraphsOf("\n   A title\n\nOne long\nsentence.\n \n  * An item\n")
    )
}
