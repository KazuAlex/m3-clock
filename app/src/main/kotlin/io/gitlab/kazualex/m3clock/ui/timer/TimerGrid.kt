// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.ColumnsUpTo
import io.gitlab.kazualex.m3clock.ui.components.CountdownRing
import io.gitlab.kazualex.m3clock.ui.components.EmptyMessage
import io.gitlab.kazualex.m3clock.ui.components.RingSize
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.formatCountdown
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

/** The timers of a tablet: like [TimerScreen], with one ring per timer, large when it is alone. */
@Composable
internal fun TimerGrid(
    timers: List<CountdownTimer>,
    largestRing: Float,
    onChange: ChangeTimer,
    onRemove: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedPages(timers, modifier, contentKey = { minOf(it.size, 2) }) { shown ->
        when (shown.size) {
            0 -> EmptyMessage(
                icon = R.drawable.ic_timer,
                title = stringResource(R.string.no_timers),
                text = stringResource(R.string.no_timers_text)
            )

            1 -> LargeTimer(shown.single(), largestRing, onChange, onRemove)

            else -> LazyVerticalGrid(
                columns = ColumnsUpTo(2, minWidth = 256.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(shown, key = { it.id }) { TimerTile(it, onChange, onRemove, Modifier.animateItem()) }
            }
        }
    }
}

@Composable
private fun LargeTimer(
    timer: CountdownTimer,
    largestRing: Float,
    onChange: ChangeTimer,
    onRemove: (CountdownTimer) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.weight(1f, fill = false)) {
            TimerRing(
                timer = timer,
                maxScale = largestRing,
                modifier = Modifier
                    .clip(RoundedCornerShape(48.dp))
                    .clickable(role = Role.Button) { onChange(timer) { toggle(it) } }
                    .padding(8.dp)
            )
            RemoveButton({ onRemove(timer) }, Modifier.align(Alignment.TopEnd))
        }
        TimerButtons(timer, onChange, Modifier.widthIn(max = 480.dp))
    }
}

@Composable
private fun TimerTile(
    timer: CountdownTimer,
    onChange: ChangeTimer,
    onRemove: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier
) {
    TimerSurface(timer, onChange, onRemove, modifier) { partColor ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TileRing(timer, partColor)
            CardButtons(timer, partColor, onChange)
        }
    }
}

@Composable
private fun TileRing(timer: CountdownTimer, overColor: Color) {
    val now by frameMillis(timer.isRunning)
    val left by remember(timer) { derivedStateOf { formatCountdown(timer.leftAt(now)) } }
    Box(Modifier.size(RingSize.Medium.diameter), contentAlignment = Alignment.Center) {
        CountdownRing(
            total = timer.total,
            left = { timer.leftAt(now) },
            ringSize = RingSize.Medium,
            modifier = Modifier.matchParentSize(),
            overColor = overColor
        )
        Column(
            modifier = Modifier.widthIn(max = 160.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = timer.label(),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Text(
                text = left,
                style = MaterialTheme.typography.displayMedium,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 44.sp)
            )
            ActionIcon(timer, Modifier.size(44.dp))
        }
    }
}

@Preview(device = "spec:width=700dp,height=800dp")
@Composable
private fun TimerGridPreview() {
    M3ClockTheme { Surface { TimerGrid(previewTimers, largestRing = 1.4f, onChange = { _, _ -> }, onRemove = {}) } }
}
