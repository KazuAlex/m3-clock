// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import io.gitlab.kazualex.m3clock.R

/** The app's logo in the chosen colors, at three o'clock like on the launch screen, or at another time. */
@Composable
internal fun Logo(modifier: Modifier = Modifier, hours: Float = 3f, minutes: Int = 0) {
    Box(modifier) {
        val colors = MaterialTheme.colorScheme
        val whole = Modifier.fillMaxSize()
        Icon(painterResource(R.drawable.widget_logo_dial), null, whole, tint = colors.primary)
        Icon(
            painter = painterResource(R.drawable.widget_logo_hour),
            contentDescription = null,
            modifier = whole.rotate(hours * 30),
            tint = colors.primaryContainer
        )
        Icon(
            painter = painterResource(R.drawable.widget_logo_minute),
            contentDescription = null,
            modifier = whole.rotate(minutes * 6f),
            tint = colors.onPrimary
        )
    }
}
