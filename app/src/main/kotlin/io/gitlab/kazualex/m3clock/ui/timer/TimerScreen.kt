// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.CountdownTimer.Phase
import io.gitlab.kazualex.m3clock.model.TIMER_DIGITS
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.model.timerDigitsToMillis
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.ControlButtons
import io.gitlab.kazualex.m3clock.ui.components.DeleteKey
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.DigitKey
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.Keypad
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.SideButton
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.components.areAnimationsOn
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.components.wavyArc
import io.gitlab.kazualex.m3clock.ui.formatCountdown
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

@Composable
fun TimerScreen(
    timer: CountdownTimer,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (timer.phase == Phase.Idle) {
        NewTimer(
            onStart = { duration, preset ->
                onNeedNotifications()
                onChange { now, _ -> copy(timer = CountdownTimer().start(now, duration, preset)) }
            },
            modifier = modifier
        )
    } else {
        StartedTimer(timer, onChange, modifier)
    }
}

@Composable
private fun NewTimer(onStart: (duration: Long, preset: TimerPreset?) -> Unit, modifier: Modifier = Modifier) {
    var digits by rememberSaveable { mutableStateOf("") }
    var preset by rememberSaveable { mutableStateOf<TimerPreset?>(null) }

    fun type(newDigits: String) {
        digits = newDigits.trimStart('0').take(TIMER_DIGITS)
        preset = null
    }

    SpreadColumn(modifier) {
        TypedTime(digits)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimerPreset.entries.forEach {
                SuggestionChip(
                    onClick = {
                        digits = "${it.minutes}00"
                        preset = it
                    },
                    label = {
                        Text(stringResource(R.string.preset_with_minutes, stringResource(it.nameRes), it.minutes))
                    }
                )
            }
        }
        Keypad(
            onDigit = { type(digits + it) },
            bottomStart = { DigitKey("00", onClick = { type(digits + "00") }, modifier = it) },
            bottomEnd = { DeleteKey(onClick = { type(digits.dropLast(1)) }, modifier = it) }
        )
        BigButton(
            onClick = { onStart(timerDigitsToMillis(digits), preset) },
            height = 72.dp,
            enabled = timerDigitsToMillis(digits) > 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconAndText(R.drawable.ic_play, stringResource(R.string.start), MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** "00h 09m 00s", with small units. */
@Composable
private fun TypedTime(digits: String) {
    val units = listOf(R.string.unit_hours, R.string.unit_minutes, R.string.unit_seconds)
    val unitStyle = MaterialTheme.typography.titleLarge
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        digits.padStart(TIMER_DIGITS, '0').chunked(2).zip(units).forEach { (value, unit) ->
            Text(
                text = buildAnnotatedString {
                    append(value)
                    withStyle(SpanStyle(fontSize = unitStyle.fontSize)) { append(stringResource(unit)) }
                },
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.run { if (digits.isEmpty()) onSurfaceVariant else primary },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StartedTimer(timer: CountdownTimer, onChange: (StateChange) -> Unit, modifier: Modifier = Modifier) {
    val isRunning = timer.phase == Phase.Running
    val action = when (timer.phase) {
        Phase.Running -> R.string.pause
        Phase.Paused -> R.string.resume
        else -> R.string.restart
    }
    SpreadColumn(modifier) {
        Spacer(Modifier.height(4.dp))
        ScaledBox(designSize = 340.dp) { scale ->
            TimerRing(timer, scale)
            TimerTexts(timer, scale)
        }
        ControlButtons(
            isRunning = isRunning,
            action = stringResource(action),
            resetDescription = stringResource(R.string.reset_timer),
            onReset = { onChange { _, _ -> copy(timer = CountdownTimer()) } },
            onToggle = { onChange { now, _ -> copy(timer = this.timer.toggle(now)) } }
        ) { buttonModifier ->
            val description = stringResource(R.string.add_minute)
            SideButton(
                onClick = { onChange { now, _ -> copy(timer = this.timer.addMinute(now)) } },
                modifier = buttonModifier.semantics { contentDescription = description }
            ) {
                Text(stringResource(R.string.plus_minute), style = MaterialTheme.typography.titleLarge, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TimerTexts(timer: CountdownTimer, scale: DesignScale) {
    val isRunning = timer.phase == Phase.Running
    val now = currentMillis(period = if (isRunning) 100 else 60_000)
    val left = timer.leftAt(now).coerceAtMost(timer.total)
    val status = when (timer.phase) {
        Phase.Running -> stringResource(R.string.ends_at, clockTime(timer.endAt))
        Phase.Paused -> stringResource(R.string.paused)
        else -> stringResource(R.string.time_is_up)
    }
    val small = TextStyle(fontSize = scale.text(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(timer.nameRes), style = small, fontWeight = FontWeight.Medium)
        Text(
            text = formatCountdown(left),
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = scale.text(if (left > HOUR) 64.dp else 80.dp),
                lineHeight = scale.text(92.dp)
            ),
            maxLines = 1
        )
        Text(status, style = small)
    }
}

/** What is left, as a wavy line that moves while the timer runs, and what is over, as a plain one. */
@Composable
private fun BoxScope.TimerRing(timer: CountdownTimer, scale: DesignScale) {
    val now by frameMillis(timer.phase == Phase.Running)
    val isWaving = remember { areAnimationsOn() }
    val leftColor = MaterialTheme.colorScheme.primary
    val overColor = MaterialTheme.colorScheme.secondaryContainer
    Spacer(
        Modifier.matchParentSize().drawWithCache {
            val radius = 156.dp.toPx() * scale.factor
            val stroke = Stroke(10.dp.toPx() * scale.factor, cap = StrokeCap.Round)
            val amplitude = 4.dp.toPx() * scale.factor
            val leftPath = Path()
            onDrawBehind {
                val leftMillis = timer.leftAt(now)
                val left = if (timer.total == 0L) 0f else leftMillis.toFloat() / timer.total
                if (left < 1 - 2 * RING_GAP) {
                    drawArc(
                        color = overColor,
                        startAngle = 360 * (left + RING_GAP) - 90,
                        sweepAngle = 360 * (1 - 2 * RING_GAP - left),
                        useCenter = false,
                        topLeft = size.center - Offset(radius, radius),
                        size = Size(radius * 2, radius * 2),
                        style = stroke
                    )
                }
                leftPath.wavyArc(
                    size.center,
                    radius,
                    amplitude,
                    waves = 20,
                    sweep = 360 * left.coerceIn(MIN_LEFT, 1f),
                    shift = if (isWaving) waveShift(leftMillis) else 0f
                )
                drawPath(leftPath, leftColor, style = stroke)
            }
        }
    )
}

/**
 * How far the waves have moved, from 0 to 1 wave. It depends on the time left only, so that they stop during a pause
 * and go on from the same place. Adding a minute does not make them jump either.
 */
internal fun waveShift(left: Long) = (-left).mod(WAVE_MILLIS) / WAVE_MILLIS.toFloat()

/** The time to move by one wave. A minute must be a multiple of it. */
private const val WAVE_MILLIS = 1_000L

private const val HOUR = 3_600_000L

/** Between the two lines, as a part of the whole circle. */
private const val RING_GAP = 0.03f

/** Keeps a dot at the top once the time is up. */
private const val MIN_LEFT = 0.0001f

@PreviewLightDark
@Composable
private fun NewTimerPreview() {
    M3ClockTheme { Surface { TimerScreen(CountdownTimer(), onChange = {}, onNeedNotifications = {}) } }
}

@PreviewLightDark
@Composable
private fun StartedTimerPreview() {
    val timer = CountdownTimer(Phase.Paused, total = 540_000, left = 372_000, preset = TimerPreset.Pasta)
    M3ClockTheme { Surface { TimerScreen(timer, onChange = {}, onNeedNotifications = {}) } }
}
