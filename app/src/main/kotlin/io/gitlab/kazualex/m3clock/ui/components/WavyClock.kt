// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.ui.clockTime

/** The time on the shape of the app. The [turn] of the shape, in degrees, is read while drawing. */
@Composable
fun WavyClock(modifier: Modifier = Modifier, maxScale: Float = 1f, turn: () -> Float = { 0f }) {
    val color = MaterialTheme.colorScheme.primary
    ScaledBox(380.dp, modifier, maxScale) { scale ->
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val radius = 178.dp.toPx() * scale.factor
                val shape = wavyCircle(size.center, radius, amplitude = 9.dp.toPx() * scale.factor, waves = 12)
                onDrawBehind { rotate(turn()) { drawPath(shape, color) } }
            }
        )
        val size = scale.text(112.dp)
        Text(
            text = clockTime(currentMillis()),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1
        )
    }
}
