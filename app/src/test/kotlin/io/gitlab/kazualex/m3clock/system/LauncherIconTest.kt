// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.DEFAULT_COLOR
import io.gitlab.kazualex.m3clock.model.ThemeColor
import io.gitlab.kazualex.m3clock.ui.theme.darkScheme
import io.gitlab.kazualex.m3clock.ui.theme.lightScheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun shownEntries() = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
        0
    ).map { it.activityInfo.name.substringAfterLast('.') }

    @Test
    fun onlyOneIcon_isShownAtATime() {
        assertEquals(listOf(DEFAULT_COLOR.name), shownEntries())
        for (color in ThemeColor.entries + DEFAULT_COLOR) {
            setLauncherIcon(context, color)
            assertEquals(listOf(color.name), shownEntries())
        }
    }

    @Test
    @Config(sdk = [26])
    fun onlyOneIcon_isShownAtATimeOnOldPhones() = onlyOneIcon_isShownAtATime()

    @Test
    fun icon_keepsTheDefaultColorUnlessAsked() {
        assertEquals(DEFAULT_COLOR, AppState(color = ThemeColor.Red).iconColor)
        assertEquals(ThemeColor.Red, AppState(color = ThemeColor.Red, matchIcon = true).iconColor)
    }

    @Test
    fun lightIcons_haveTheColorsOfTheTheme() {
        for (color in ThemeColor.entries) {
            val (background, logo) = iconColors(color)
            assertEquals(color.name, color.lightScheme.primaryContainer.toArgb(), background)
            assertEquals(color.name, color.lightScheme.primary.toArgb(), logo)
        }
    }

    @Test
    @Config(qualifiers = "night")
    fun darkIcons_haveTheColorsOfTheTheme() {
        val backgrounds = ThemeColor.entries.map { color ->
            val (background, logo) = iconColors(color)
            assertEquals(color.name, color.darkScheme.primary.toArgb(), logo)
            background
        }
        assertEquals("one background each", backgrounds.size, backgrounds.toSet().size)
    }

    /** Of the background, then of the logo, a little below its top. */
    private fun iconColors(color: ThemeColor): Pair<Int, Int> {
        val manager = context.packageManager
        val entry = manager.getActivityInfo(launcherEntry(context, color), MATCH_DISABLED_COMPONENTS)
        val icon = entry.loadIcon(manager) as AdaptiveIconDrawable
        return icon.background.toBitmap(108, 108).getPixel(54, 54) to
            icon.foreground.toBitmap(108, 108).getPixel(54, 32)
    }
}
