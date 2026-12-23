// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.sound

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.nameRes

/** How the volume rises, then stays. A dot follows the [preview] while it plays. */
@Composable
internal fun RiseCurve(alert: Alert, preview: SoundPreview, modifier: Modifier = Modifier) {
    val isPlaying = preview.playing != null
    val now by frameMillis(isPlaying)
    val line = MaterialTheme.colorScheme.primary
    val area = MaterialTheme.colorScheme.secondaryContainer
    val background = MaterialTheme.colorScheme.surfaceContainer
    val riseWidth by animateDpAsState(alert.riseWidth)
    Canvas(modifier.height(52.dp)) {
        val margin = 4.dp.toPx()
        val end = size.width - margin
        val rise = riseWidth.toPx() * size.width / DESIGN_WIDTH.toPx()
        fun point(x: Float): Offset {
            val progress = ((x - margin) / rise).coerceIn(0f, 1f)
            val level = 0.06f + 0.94f * progress * progress * (3 - 2 * progress)
            return Offset(x, 48.dp.toPx() - 44.dp.toPx() * alert.volume / 100 * level)
        }

        val curve = Path().apply {
            for (step in 0..CURVE_STEPS) {
                val (x, y) = point(margin + (end - margin) * step / CURVE_STEPS)
                if (step == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        val under = Path().apply {
            addPath(curve)
            lineTo(end, 50.dp.toPx())
            lineTo(margin, 50.dp.toPx())
            close()
        }
        drawPath(under, area)
        drawPath(curve, line, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (isPlaying) {
            val progress = (now - preview.startedAt).coerceAtLeast(0).toFloat() / SoundPreview.RISE
            val head = point((margin + rise * progress).coerceAtMost(end))
            drawCircle(background, radius = 9.5.dp.toPx(), center = head)
            drawCircle(line, radius = 6.5.dp.toPx(), center = head)
        }
    }
}

private val DESIGN_WIDTH = 348.dp
private const val CURVE_STEPS = 68

/** Not to scale, as 10 minutes are 40 times longer than 15 seconds. */
private val Alert.riseWidth
    get() = when (riseSeconds) {
        15 -> 50.dp
        30 -> 90.dp
        60 -> 140.dp
        300 -> 220.dp
        else -> 300.dp
    }

@Composable
internal fun BuzzChoice(selected: Buzz, onSelect: (Buzz) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Buzz.entries.forEachIndexed { index, buzz ->
            val isSelected = buzz == selected
            val start by animateDpAsState(
                if (isSelected) {
                    28.dp
                } else if (index == 0) {
                    24.dp
                } else {
                    8.dp
                }
            )
            val end by animateDpAsState(
                if (isSelected) {
                    28.dp
                } else if (index == Buzz.entries.lastIndex) {
                    24.dp
                } else {
                    8.dp
                }
            )
            val color by animateColorAsState(
                MaterialTheme.colorScheme.run { if (isSelected) primary else surfaceContainerHighest }
            )
            val contentColor = MaterialTheme.colorScheme.run { if (isSelected) onPrimary else onSurfaceVariant }
            Surface(
                color = color,
                contentColor = contentColor,
                shape = RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(buzz) }
                        .height(72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                ) {
                    BuzzDrawing(buzz, contentColor)
                    Text(stringResource(buzz.nameRes), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BuzzDrawing(buzz: Buzz, color: Color) {
    Canvas(Modifier.size(width = 56.dp, height = 26.dp)) {
        buzz.bars.forEach { (x, reach) ->
            drawLine(
                color = color,
                start = Offset(x.dp.toPx(), center.y - reach.dp.toPx()),
                end = Offset(x.dp.toPx(), center.y + reach.dp.toPx()),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/** Where each bar is, and how far it reaches above and below the middle. */
private val Buzz.bars: List<Pair<Int, Int>>
    get() = when (this) {
        Buzz.Soft -> listOf(4, 16, 28, 40, 52).map { it to 3 }
        Buzz.Pulse -> listOf(4, 16, 28, 40, 52).map { it to 7 }
        Buzz.Heartbeat -> listOf(6 to 5, 14 to 11, 30 to 5, 38 to 11, 52 to 5)
        Buzz.Strong -> listOf(4, 12, 20, 28, 36, 44, 52).map { it to 11 }
    }
