// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlin.math.roundToInt

/**
 * The 24 hours on two circles: 1 to 12 outside, 13 to 0 inside. [onTurn] gets the hours the hand
 * goes through while it is dragged, [onPick] the one it is left on, or that is tapped.
 */
@Composable
fun HourDial(
    hour: Int,
    onTurn: (Int) -> Unit,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxScale: Float = 1f
) {
    val isInner = hour == 0 || hour > 12
    val hand = DialHand(hour % 12f, start = 0f, end = (if (isInner) INNER_RADIUS else OUTER_RADIUS).value)
    Dial(
        value = hour,
        hand = hand,
        valueAt = ::hourAt,
        onTurn = onTurn,
        onRelease = onPick,
        maxScale = maxScale,
        modifier = modifier
    ) { scale ->
        for (position in 0 until 12) {
            val outer = if (position == 0) 12 else position
            val inner = if (position == 0) 0 else position + 12
            Number(
                text = "$outer",
                description = pluralStringResource(R.plurals.hours_value, outer, outer),
                isSelected = hour == outer,
                onClick = { onPick(outer) },
                scale = scale,
                place = DialPlace(position, OUTER_RADIUS)
            )
            Number(
                text = "$inner".padStart(2, '0'),
                description = pluralStringResource(R.plurals.hours_value, inner, inner),
                isSelected = hour == inner,
                onClick = { onPick(inner) },
                scale = scale,
                place = DialPlace(position, INNER_RADIUS),
                // Hides the hand, which passes behind.
                background = if (hour == outer) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent
            )
        }
    }
}

private fun hourAt(position: Float, isOuter: Boolean): Int {
    val hour = position.roundToInt() % 12
    return if (isOuter) (if (hour == 0) 12 else hour) else (if (hour == 0) 0 else hour + 12)
}

/** Every five minutes around. The hand and the buttons also give the minutes in between. */
@Composable
fun MinuteDial(minute: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier, maxScale: Float = 1f) {
    Dial(
        value = minute,
        hand = DialHand(minute / 5f, start = 66f, end = OUTER_RADIUS.value),
        valueAt = { position, _ -> (position * 5).roundToInt() % 60 },
        onTurn = onPick,
        onRelease = onPick,
        maxScale = maxScale,
        modifier = modifier
    ) { scale ->
        for (position in 0 until 12) {
            val value = position * 5
            Number(
                text = "$value".padStart(2, '0'),
                description = pluralStringResource(R.plurals.minutes_value, value, value),
                isSelected = minute == value,
                onClick = { onPick(value) },
                scale = scale,
                place = DialPlace(position, OUTER_RADIUS)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalIconButton({ onPick((minute + 59) % 60) }, Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.minute_less))
            }
            FilledTonalIconButton({ onPick((minute + 1) % 60) }, Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.minute_more))
            }
        }
    }
}

/** A place on the dial: one of the 12 directions, from the top, at some distance from the center. */
private data class DialPlace(val position: Int, val radius: Dp)

@Composable
private fun Dial(
    value: Int,
    hand: DialHand,
    valueAt: (position: Float, isOuter: Boolean) -> Int,
    onTurn: (Int) -> Unit,
    onRelease: (Int) -> Unit,
    maxScale: Float,
    modifier: Modifier = Modifier,
    numbers: @Composable BoxScope.(scale: DesignScale) -> Unit
) {
    val currentValue by rememberUpdatedState(value)
    val currentValueAt by rememberUpdatedState(valueAt)
    val currentHand by rememberUpdatedState(hand)
    val currentOnTurn by rememberUpdatedState(onTurn)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val haptics = LocalHapticFeedback.current
    val drag = Modifier.pointerInput(haptics) {
        var ring = DialRing(RING_LIMIT, isOuter = true, grabbedAt = 0f)
        // The finger can move several times, or leave, before the new value comes back.
        var turned = 0
        detectHandDrag(
            dialSize = DIAL_SIZE.value,
            onGrab = {
                turned = currentValue
                ring = DialRing(RING_LIMIT, currentHand.end > RING_LIMIT, it.getDistance())
                currentHand.isUnder(it)
            },
            onTurn = {
                ring.moveTo(it.getDistance())
                val next = currentValueAt(dialPosition(it), ring.isOuter)
                if (next != turned) {
                    turned = next
                    currentOnTurn(next)
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            },
            onRelease = { currentOnRelease(turned) }
        )
    }
    ScaledBox(DIAL_SIZE, modifier.then(drag), maxScale) { scale ->
        val handColor = MaterialTheme.colorScheme.primary
        Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape))
        Canvas(Modifier.matchParentSize()) {
            val direction = dialDirection(hand.position)
            val end = center + direction * (hand.end.dp.toPx() * scale.factor)
            val start = center + direction * (hand.start.dp.toPx() * scale.factor)
            if (hand.start == 0f) drawCircle(handColor, radius = 4.dp.toPx())
            drawLine(handColor, start, end, strokeWidth = 2.dp.toPx())
            drawCircle(handColor, radius = 22.dp.toPx() * scale.factor, center = end)
        }
        numbers(scale)
    }
}

@Composable
private fun Number(
    text: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    place: DialPlace,
    scale: DesignScale,
    background: Color = Color.Transparent
) {
    val direction = dialDirection(place.position.toFloat())
    val isInner = place.radius == INNER_RADIUS
    Box(
        modifier = Modifier
            .offset(x = place.radius * scale.factor * direction.x, y = place.radius * scale.factor * direction.y)
            .size(44.dp * scale.factor)
            .clip(CircleShape)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(28.dp * scale.factor).background(background, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = TextStyle(fontSize = scale.text(if (isInner) 14.dp else 16.dp)),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isInner -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.clearAndSetSemantics { contentDescription = description }
            )
        }
    }
}

private val OUTER_RADIUS = 114.dp
private val INNER_RADIUS = 72.dp
private val DIAL_SIZE = 280.dp

/** Halfway between the two circles. */
private const val RING_LIMIT = 93f

@PreviewLightDark
@Composable
private fun HourDialPreview() {
    M3ClockTheme { Surface { HourDial(hour = 7, onTurn = {}, onPick = {}) } }
}

@PreviewLightDark
@Composable
private fun MinuteDialPreview() {
    M3ClockTheme { Surface { MinuteDial(minute = 47, onPick = {}) } }
}
