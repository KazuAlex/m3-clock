package io.gitlab.kazualex.m3clock.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ThemeColor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The system splash screen reads XML colors, which must match the Compose theme that follows it. */
@RunWith(AndroidJUnit4::class)
class SplashColorsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun lightSplash_matchesTheme() {
        assertSplashMatches(ThemeColor.LightGreen.lightScheme, R.style.Theme_M3Clock_Splash)
        assertSplashMatches(ThemeColor.LightGreen.darkScheme, R.style.Theme_M3Clock_Splash_Dark)
    }

    @Test
    @Config(qualifiers = "night")
    fun darkSplash_matchesTheme() {
        assertSplashMatches(ThemeColor.LightGreen.darkScheme, R.style.Theme_M3Clock_Splash)
        assertSplashMatches(ThemeColor.LightGreen.lightScheme, R.style.Theme_M3Clock_Splash_Light)
    }

    private fun assertSplashMatches(scheme: ColorScheme, style: Int) {
        val theme = context.resources.newTheme().apply { applyStyle(style, true) }
        fun color(attribute: Int) = TypedValue().also { theme.resolveAttribute(attribute, it, true) }.data

        assertEquals(scheme.surface.toArgb(), color(androidx.core.splashscreen.R.attr.windowSplashScreenBackground))
        assertEquals(scheme.primary.toArgb(), color(R.attr.splashLogo))
        assertEquals(scheme.primaryContainer.toArgb(), color(R.attr.splashLogoHourHand))
        assertEquals(scheme.onPrimary.toArgb(), color(R.attr.splashLogoMinuteHand))
    }
}
