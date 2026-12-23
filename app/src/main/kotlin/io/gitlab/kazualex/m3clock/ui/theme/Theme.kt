// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.theme

import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.TextStyle
import io.gitlab.kazualex.m3clock.model.DEFAULT_COLOR
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.ThemeColor

@Composable
fun M3ClockTheme(look: Look = Look.System, color: ThemeColor = DEFAULT_COLOR, content: @Composable () -> Unit) {
    val isDark = when (look) {
        Look.Light -> false
        Look.Dark -> true
        Look.System -> isSystemInDarkTheme()
    }
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(activity, isDark) {
        // The status bar icons follow the app's theme, not the phone's.
        val bars = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { isDark }
        activity?.enableEdgeToEdge(bars, bars)
    }
    MaterialTheme(colorScheme = color.scheme(isDark), typography = typography, content = content)
}

/** Digits of equal width, so that running times do not wobble. */
private val typography = Typography().run {
    copy(
        displayLarge = displayLarge.tabular(),
        displayMedium = displayMedium.tabular(),
        displaySmall = displaySmall.tabular(),
        headlineLarge = headlineLarge.tabular(),
        headlineMedium = headlineMedium.tabular(),
        titleLarge = titleLarge.tabular(),
        bodyLarge = bodyLarge.tabular(),
        bodyMedium = bodyMedium.tabular()
    )
}

private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")
