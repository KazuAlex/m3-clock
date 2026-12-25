// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.ui.components.areAnimationsOn
import io.gitlab.kazualex.m3clock.ui.components.wavyArc

internal enum class RingSize(
    val diameter: Dp,
    val radius: Dp,
    val stroke: Dp,
    val amplitude: Dp,
    /** An even number, for [waveShift]. */
    val waves: Int,
    /** Between the two lines, in degrees. */
    val gap: Float
) {
    Large(diameter = 340.dp, radius = 156.dp, stroke = 10.dp, amplitude = 4.dp, waves = 20, gap = 13f),
    Small(diameter = 128.dp, radius = 56.dp, stroke = 8.dp, amplitude = 2.2.dp, waves = 12, gap = 18f)
}

/** What is left, as a wavy line that moves while the timer runs, and what is over, as a plain one. */
@Composable
internal fun TimerRing(
    timer: CountdownTimer,
    now: () -> Long,
    ringSize: RingSize,
    modifier: Modifier = Modifier,
    overColor: Color = MaterialTheme.colorScheme.secondaryContainer
) {
    val isWaving = remember { areAnimationsOn() }
    val leftColor = MaterialTheme.colorScheme.primary
    Spacer(
        modifier.drawWithCache {
            val scale = size.minDimension / ringSize.diameter.toPx()
            val radius = ringSize.radius.toPx() * scale
            val amplitude = ringSize.amplitude.toPx() * scale
            val stroke = Stroke(ringSize.stroke.toPx() * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val leftPath = Path()
            onDrawBehind {
                val left = timer.leftAt(now())
                val sweep = if (left == 0L) 0f else (360f * left / timer.total).coerceAtLeast(MIN_SWEEP)
                val gap = if (left == 0L) 0f else ringSize.gap
                val overSweep = 360 - sweep - 2 * gap
                if (overSweep > 0) {
                    drawArc(
                        color = overColor,
                        startAngle = sweep + gap - 90,
                        sweepAngle = overSweep,
                        useCenter = false,
                        topLeft = size.center - Offset(radius, radius),
                        size = Size(radius * 2, radius * 2),
                        style = stroke
                    )
                }
                if (left == 0L) return@onDrawBehind
                val shift = if (isWaving) waveShift(left) else 0f
                leftPath.wavyArc(size.center, radius, amplitude, ringSize.waves, sweep, shift)
                drawPath(leftPath, leftColor, style = stroke)
            }
        }
    )
}

/**
 * How far the waves are, in degrees: they go back to the top along with the end of the line. It depends on the time
 * left only, so that they stop during a pause and go on from the same place. Adding a minute does not make them jump
 * either: it is two turns and a half, which looks the same with an even number of waves.
 */
internal fun waveShift(left: Long) = left % WAVE_TURN_MILLIS * 360f / WAVE_TURN_MILLIS

private const val WAVE_TURN_MILLIS = 24_000L

/** Keeps a dot until the time is up. */
private const val MIN_SWEEP = 0.5f
