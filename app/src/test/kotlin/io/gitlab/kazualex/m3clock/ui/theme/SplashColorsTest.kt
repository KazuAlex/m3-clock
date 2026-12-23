package io.gitlab.kazualex.m3clock.ui.theme

import android.content.Context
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
    fun lightSplash_matchesTheme() = assertSplashMatches(ThemeColor.LightGreen.lightScheme)

    @Test
    @Config(qualifiers = "night")
    fun darkSplash_matchesTheme() = assertSplashMatches(ThemeColor.LightGreen.darkScheme)

    private fun assertSplashMatches(scheme: ColorScheme) {
        assertEquals(scheme.surface.toArgb(), context.getColor(R.color.splash_background))
        assertEquals(scheme.primary.toArgb(), context.getColor(R.color.splash_logo))
        assertEquals(scheme.primaryContainer.toArgb(), context.getColor(R.color.splash_logo_hour_hand))
        assertEquals(scheme.onPrimary.toArgb(), context.getColor(R.color.splash_logo_minute_hand))
    }
}
