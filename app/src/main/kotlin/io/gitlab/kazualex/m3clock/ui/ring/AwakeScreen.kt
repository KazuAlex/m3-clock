// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ANSWER_LIMIT
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.CountdownRing
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.RingSize
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.formatShortCountdown
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.windowLayout
import io.gitlab.kazualex.m3clock.ui.withoutAnswer

/** Once the alarm is stopped. Without an answer in time, it is as if it had been snoozed. */
@Composable
fun AwakeScreen(active: ActiveAlarm, onSnooze: () -> Unit, onAwake: () -> Unit, modifier: Modifier = Modifier) {
    val now by frameMillis(isRunning = true)
    val end = active.askedUntil ?: 0
    fun left() = (end - now).coerceIn(0, ANSWER_LIMIT)

    // The ring unrolls, while the buttons come up.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(ENTRANCE_MILLIS, easing = FastOutSlowInEasing)) }

    RingLayout(
        title = { style ->
            Column(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.are_you_awake),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = LocalContext.current.withoutAnswer(active),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        drawing = {
            ScaledBox(RingSize.Large.diameter, it, maxScale = if (windowLayout().isTablet) 1.6f else 1f) { scale ->
                CountdownRing(
                    total = ANSWER_LIMIT,
                    left = { (left() * entrance.value).toLong() },
                    ringSize = RingSize.Large,
                    modifier = Modifier.matchParentSize()
                )
                val text by remember(end) { derivedStateOf { formatShortCountdown(left()) } }
                Text(
                    text = text,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = scale.text(96.dp),
                        lineHeight = scale.text(104.dp)
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        },
        modifier = modifier.background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .graphicsLayer { translationY = (1 - entrance.value) * BUTTONS_RISE.toPx() },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active.canSnooze) {
                SnoozeButton(
                    active = active,
                    onSnooze = onSnooze,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    detailColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            BigButton(onAwake, height = 96.dp, modifier = Modifier.fillMaxWidth()) {
                IconAndText(
                    icon = R.drawable.ic_light_mode,
                    text = stringResource(R.string.i_am_up),
                    style = MaterialTheme.typography.headlineSmall,
                    iconSize = 32.dp
                )
            }
        }
    }
}

private const val ENTRANCE_MILLIS = 700

/** No more than the space under them, where they would be cut. */
private val BUTTONS_RISE = 16.dp

@PreviewLightDark
@Composable
private fun AwakePreview() {
    val active = ActiveAlarm(Alarm(), ringingSince = 0, askedUntil = System.currentTimeMillis() + ANSWER_LIMIT)
    M3ClockTheme { AwakeScreen(active, onSnooze = {}, onAwake = {}) }
}
