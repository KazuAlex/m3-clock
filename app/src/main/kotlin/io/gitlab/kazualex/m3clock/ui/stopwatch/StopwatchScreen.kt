// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.stopwatch

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Lap
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.ui.components.ControlButtons
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.SideButton
import io.gitlab.kazualex.m3clock.ui.components.areAnimationsOn
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.components.wavyCircle
import io.gitlab.kazualex.m3clock.ui.formatLap
import io.gitlab.kazualex.m3clock.ui.stopwatchParts
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.text.DecimalFormatSymbols

@Composable
fun StopwatchScreen(
    stopwatch: Stopwatch,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Gives way to the laps and the buttons on a short screen.
        Elapsed(stopwatch, Modifier.weight(3f, fill = false))
        Laps(stopwatch, Modifier.weight(2f).padding(top = 16.dp, bottom = 12.dp))
        StopwatchButtons(stopwatch, onChange, onNeedNotifications, Modifier.padding(bottom = 16.dp))
    }
}

@Composable
internal fun StopwatchButtons(
    stopwatch: Stopwatch,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val action = when {
        stopwatch.isRunning -> R.string.pause
        stopwatch.counted > 0 -> R.string.resume
        else -> R.string.start
    }
    ControlButtons(
        isRunning = stopwatch.isRunning,
        action = stringResource(action),
        resetDescription = stringResource(R.string.reset_stopwatch),
        onReset = { onChange { _, _ -> copy(stopwatch = Stopwatch()) } },
        onToggle = {
            onNeedNotifications()
            onChange { now, _ -> copy(stopwatch = this.stopwatch.toggle(now)) }
        },
        modifier = modifier
    ) {
        SideButton(onClick = { onChange { now, _ -> copy(stopwatch = this.stopwatch.lap(now)) } }, modifier = it) {
            Text(stringResource(R.string.lap), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
}

@Composable
internal fun Elapsed(stopwatch: Stopwatch, modifier: Modifier = Modifier, maxScale: Float = 1f) {
    ScaledBox(300.dp, modifier, maxScale) { ElapsedTime(stopwatch, it) }
}

@Composable
private fun BoxScope.ElapsedTime(stopwatch: Stopwatch, scale: DesignScale) {
    val now by frameMillis(stopwatch.isRunning)
    val color = MaterialTheme.colorScheme.primaryContainer
    val isTurning = remember { areAnimationsOn() }
    Spacer(
        Modifier.matchParentSize().drawWithCache {
            val shape =
                wavyCircle(
                    size.center,
                    140.dp.toPx() * scale.factor,
                    amplitude = 7.dp.toPx() * scale.factor,
                    waves = 12
                )
            onDrawBehind {
                // One turn per minute, like a second hand.
                val turn = if (isTurning) stopwatch.elapsedAt(now) % MINUTE * 360f / MINUTE else 0f
                rotate(turn) { drawPath(shape, color) }
            }
        }
    )
    val (time, hundredths) = stopwatchParts(stopwatch.elapsedAt(now))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val style = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(time, style = style.copy(fontSize = scale.text(72.dp), lineHeight = scale.text(76.dp)), maxLines = 1)
        Text(hundredths, style = style.copy(fontSize = scale.text(32.dp), lineHeight = scale.text(40.dp)))
    }
}

@Composable
internal fun Laps(stopwatch: Stopwatch, modifier: Modifier = Modifier) {
    val laps = remember(stopwatch.laps) { stopwatch.lapResults().reversed() }
    val listState = rememberLazyListState()
    LaunchedEffect(laps.size) { listState.animateScrollToItem(0) }
    LazyColumn(modifier.fillMaxSize(), listState) {
        items(laps, key = { it.number }) { lap ->
            LapRow(lap, Modifier.animateItem())
            HorizontalDivider()
        }
    }
}

@Composable
private fun LapRow(lap: Lap, modifier: Modifier = Modifier) {
    val separator = DecimalFormatSymbols.getInstance(LocalConfiguration.current.locales[0]).decimalSeparator
    Row(modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.lap_number, lap.number), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (lap.isFastest) {
                LapTag(stringResource(R.string.fastest), isHighlighted = true)
            } else if (lap.isSlowest) {
                LapTag(stringResource(R.string.slowest), isHighlighted = false)
            }
        }
        Text(formatLap(lap.time, separator), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = formatLap(lap.total, separator),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp).widthIn(min = 72.dp)
        )
    }
}

@Composable
private fun LapTag(text: String, isHighlighted: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.run { if (isHighlighted) primaryContainer else surfaceContainerHighest }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

private const val MINUTE = 60_000L

@PreviewLightDark
@Composable
private fun StopwatchPreview() {
    val stopwatch = Stopwatch(counted = 254_370, laps = listOf(61_240, 119_870, 184_560, 246_110))
    M3ClockTheme { Surface { StopwatchScreen(stopwatch, onChange = {}, onNeedNotifications = {}) } }
}
