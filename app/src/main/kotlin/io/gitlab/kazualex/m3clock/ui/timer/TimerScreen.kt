// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.CountdownTimer.Phase
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.ChangingIcon
import io.gitlab.kazualex.m3clock.ui.components.CountdownRing
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.RingSize
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.formatCountdown
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

/** Applies a change to a timer, at the current time. */
internal typealias ChangeTimer = (CountdownTimer, CountdownTimer.(now: Long) -> CountdownTimer) -> Unit

/** A single timer takes the whole screen. From two, they become a list. */
@Composable
fun TimerScreen(
    timers: List<CountdownTimer>,
    onChange: (StateChange) -> Unit,
    onRemove: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier
) {
    fun change(timer: CountdownTimer, change: CountdownTimer.(now: Long) -> CountdownTimer) =
        onChange { now, _ -> changeTimer(timer.id) { change(now) } }

    AnimatedPages(timers, modifier, contentKey = { it.size == 1 }) { shown ->
        if (shown.size == 1) {
            SingleTimer(shown.single(), ::change, onRemove)
            return@AnimatedPages
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ADD_BUTTON_SPACE),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(shown, key = { it.id }) { TimerCard(it, ::change, onRemove, Modifier.animateItem()) }
        }
    }
}

@Composable
private fun SingleTimer(timer: CountdownTimer, onChange: ChangeTimer, onRemove: (CountdownTimer) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = ADD_BUTTON_SPACE),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(48.dp))
                    .clickable(role = Role.Button) { onChange(timer) { toggle(it) } }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                TimerRing(timer)
            }
            RemoveButton({ onRemove(timer) }, Modifier.align(Alignment.TopEnd).offset(x = 12.dp))
        }
        TimerButtons(timer, onChange)
    }
}

@Composable
internal fun TimerRing(timer: CountdownTimer, modifier: Modifier = Modifier, maxScale: Float = 1f) {
    ScaledBox(RingSize.Large.diameter, modifier, maxScale) { scale ->
        val now by frameMillis(timer.isRunning)
        val left by remember(timer) { derivedStateOf { formatCountdown(timer.leftAt(now)) } }
        CountdownRing(timer.total, { timer.leftAt(now) }, RingSize.Large, Modifier.matchParentSize())
        TimerTexts(timer, left, scale)
    }
}

@Composable
internal fun TimerButtons(timer: CountdownTimer, onChange: ChangeTimer, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val color = MaterialTheme.colorScheme.secondaryContainer
        val textStyle = MaterialTheme.typography.titleMedium
        BigButton(
            onClick = { onChange(timer) { reset() } },
            height = 72.dp,
            radius = 28.dp,
            color = color,
            modifier = Modifier.weight(1f)
        ) {
            Icon(painterResource(R.drawable.ic_replay), null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.reset), style = textStyle, maxLines = 1)
        }
        val description = stringResource(R.string.add_minute)
        BigButton(
            onClick = { onChange(timer) { addMinute(it) } },
            height = 72.dp,
            radius = 28.dp,
            color = color,
            modifier = Modifier.weight(1f).semantics { contentDescription = description }
        ) {
            Text(stringResource(R.string.plus_minute), style = textStyle, maxLines = 1)
        }
    }
}

@Composable
private fun TimerTexts(timer: CountdownTimer, left: String, scale: DesignScale) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = timer.label(),
            style = TextStyle(fontSize = scale.text(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 56.dp)
        )
        Text(
            text = left,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = scale.text(if (left.length > MINUTES_LENGTH) 64.dp else 80.dp),
                lineHeight = scale.text(84.dp)
            ),
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        ActionIcon(timer, Modifier.size(56.dp * scale.factor))
    }
}

@Composable
private fun TimerCard(
    timer: CountdownTimer,
    onChange: ChangeTimer,
    onRemove: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier
) {
    TimerSurface(timer, onChange, onRemove, modifier) { partColor ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val now by frameMillis(timer.isRunning)
            val left by remember(timer) { derivedStateOf { formatCountdown(timer.leftAt(now)) } }
            Box(Modifier.size(RingSize.Small.diameter), contentAlignment = Alignment.Center) {
                CountdownRing(
                    total = timer.total,
                    left = { timer.leftAt(now) },
                    ringSize = RingSize.Small,
                    modifier = Modifier.matchParentSize(),
                    overColor = partColor
                )
                ActionIcon(timer, Modifier.size(48.dp))
            }
            Column(Modifier.weight(1f).heightIn(min = 136.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = timer.label(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 36.dp)
                )
                Text(
                    text = left,
                    style = MaterialTheme.typography.displayMedium,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 45.sp)
                )
                CardButtons(timer, partColor, onChange)
            }
        }
    }
}

/** What the timers of a list have in common. The content gets the color of the parts that stand out. */
@Composable
internal fun TimerSurface(
    timer: CountdownTimer,
    onChange: ChangeTimer,
    onRemove: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (partColor: Color) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val partColor by animateColorAsState(if (timer.isDone) colors.surface else colors.secondaryContainer)
    val color by animateColorAsState(if (timer.isDone) colors.primaryContainer else colors.surfaceContainer)
    Box(modifier) {
        Surface(
            onClick = { onChange(timer) { toggle(it) } },
            modifier = Modifier.semantics { role = Role.Button },
            shape = RoundedCornerShape(28.dp),
            color = color,
            contentColor = if (timer.isDone) colors.onPrimaryContainer else colors.onSurface
        ) {
            content(partColor)
        }
        RemoveButton({ onRemove(timer) }, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

@Composable
internal fun CardButtons(timer: CountdownTimer, color: Color, onChange: ChangeTimer) {
    val contentColor = MaterialTheme.colorScheme.run { if (timer.isDone) onSurface else onSecondaryContainer }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton({
            onChange(timer) { reset() }
        }, height = 48.dp, Modifier.weight(1f), color = color, contentColor = contentColor) {
            Icon(painterResource(R.drawable.ic_replay), stringResource(R.string.reset_timer))
        }
        val description = stringResource(R.string.add_minute)
        BigButton(
            onClick = { onChange(timer) { addMinute(it) } },
            height = 48.dp,
            color = color,
            contentColor = contentColor,
            modifier = Modifier.weight(1f).semantics { contentDescription = description }
        ) {
            Text(
                text = stringResource(R.string.plus_minute),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp)
            )
        }
    }
}

@Composable
internal fun RemoveButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) {
        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.delete_timer))
    }
}

/** What a click on the timer does. */
@Composable
internal fun ActionIcon(timer: CountdownTimer, modifier: Modifier = Modifier) {
    val action = when {
        timer.isRunning -> R.string.pause
        timer.isDone -> R.string.restart
        timer.isReset -> R.string.start
        else -> R.string.resume
    }
    ChangingIcon(
        icon = if (timer.isRunning) R.drawable.ic_pause else R.drawable.ic_play,
        contentDescription = stringResource(action),
        modifier = modifier,
        tint = MaterialTheme.colorScheme.primary
    )
}

@Composable
internal fun CountdownTimer.label() =
    if (isDone) stringResource(R.string.time_is_up) else LocalContext.current.nameOf(this)

/** So that the button to add a timer never hides the last one. */
private val ADD_BUTTON_SPACE = 112.dp

/** Without hours: "59:59". */
private const val MINUTES_LENGTH = 5

@PreviewLightDark
@Composable
private fun SingleTimerPreview() {
    val timer = CountdownTimer(total = 300_000, left = 222_000)
    M3ClockTheme { Surface { TimerScreen(listOf(timer), onChange = {}, onRemove = {}) } }
}

internal val previewTimers = listOf(
    CountdownTimer(id = 3, total = 300_000, left = 222_000),
    CountdownTimer(id = 2, total = 5_400_000, left = 4_210_000),
    CountdownTimer(id = 1, Phase.Done, total = 240_000, preset = TimerPreset.Tea)
)

@PreviewLightDark
@Composable
private fun TimersPreview() {
    M3ClockTheme { Surface { TimerScreen(previewTimers, onChange = {}, onRemove = {}) } }
}
