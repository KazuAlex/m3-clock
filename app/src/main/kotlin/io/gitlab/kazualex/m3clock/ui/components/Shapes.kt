// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** A circle whose edge goes in and out [waves] times. Starts at the top and turns clockwise. */
fun wavyCircle(center: Offset, radius: Float, amplitude: Float, waves: Int) = Path().apply {
    wavyArc(center, radius, amplitude, waves, sweep = 359f)
    close()
}

/**
 * Replaces this path with the first [sweep] degrees of a [wavyCircle]. The waves are moved clockwise by [shift]
 * degrees, while both ends of the line stay at the same angle.
 */
fun Path.wavyArc(center: Offset, radius: Float, amplitude: Float, waves: Int, sweep: Float, shift: Float = 0f) {
    rewind()
    for (step in 0..ceil(sweep).toInt()) {
        val angle = minOf(step.toFloat(), sweep) * PI / 180
        val distance = radius + amplitude * cos(waves * (angle - shift * PI / 180))
        val x = center.x + (distance * sin(angle)).toFloat()
        val y = center.y - (distance * cos(angle)).toFloat()
        if (step == 0) moveTo(x, y) else lineTo(x, y)
    }
}

/** The corners of an item in a group: large outside, small between two items. */
fun groupShape(index: Int, count: Int): RoundedCornerShape {
    val top = if (index == 0) 16.dp else 4.dp
    val bottom = if (index == count - 1) 16.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * A square of [designSize], smaller where there is less room, and up to [maxScale] times larger. The content gets the
 * scale to apply to what it draws.
 */
@Composable
fun ScaledBox(
    designSize: Dp,
    modifier: Modifier = Modifier,
    maxScale: Float = 1f,
    content: @Composable BoxScope.(scale: DesignScale) -> Unit
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight, designSize * maxScale)
        Box(Modifier.size(side), contentAlignment = Alignment.Center) { content(DesignScale(side / designSize)) }
    }
}

@JvmInline
value class DesignScale(val factor: Float) {
    /** Keeps text inside the drawing, whatever the phone's font size. */
    @Composable
    fun text(size: Dp): TextUnit = with(LocalDensity.current) { (size * factor).toSp() }
}
