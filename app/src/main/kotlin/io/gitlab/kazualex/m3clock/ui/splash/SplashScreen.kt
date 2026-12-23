// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.splash

import android.view.ContextThemeWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlinx.coroutines.delay

private const val TEXT_FADE_MILLIS = 250
private const val HOLD_MILLIS = 650L

/**
 * Takes over from the system splash screen, which cannot show text. The logo is drawn at the same
 * size and place, so only the name and tagline appear to fade in.
 */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val currentOnFinish by rememberUpdatedState(onFinish)
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        textAlpha.animateTo(1f, tween(TEXT_FADE_MILLIS))
        delay(HOLD_MILLIS)
        currentOnFinish()
    }

    SplashContent(textAlpha = { textAlpha.value })
}

@Composable
private fun SplashContent(textAlpha: () -> Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val theme = if (isDark) R.style.Theme_M3Clock_Splash_Dark else R.style.Theme_M3Clock_Splash_Light
        CompositionLocalProvider(LocalContext provides ContextThemeWrapper(LocalContext.current, theme)) {
            Image(
                painter = painterResource(R.drawable.ic_splash),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize(288.dp)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 40.dp)
                .graphicsLayer { alpha = textAlpha() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SplashPreview() {
    M3ClockTheme { SplashContent(textAlpha = { 1f }) }
}
