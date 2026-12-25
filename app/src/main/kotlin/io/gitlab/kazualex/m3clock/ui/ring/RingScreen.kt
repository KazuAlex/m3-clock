// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.components.areAnimationsOn
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.components.frameMillis
import io.gitlab.kazualex.m3clock.ui.components.wavyCircle
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

@Composable
fun RingScreen(active: ActiveAlarm, onSnooze: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    SpreadColumn(modifier.background(MaterialTheme.colorScheme.primaryContainer).safeDrawingPadding()) {
        Text(
            text = LocalContext.current.nameOf(active.alarm),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 40.dp)
        )
        ScaledBox(designSize = 380.dp) { TurningClock(it) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (active.canSnooze) SnoozeButton(active, onSnooze)
            BigButton(onStop, height = 96.dp, modifier = Modifier.fillMaxWidth()) {
                val (icon, text) = when (active.alarm.challenge.type) {
                    ChallengeType.None -> R.drawable.ic_alarm_off to R.string.dismiss
                    ChallengeType.Math -> R.drawable.ic_calculate to R.string.solve_to_dismiss
                    ChallengeType.Qr -> R.drawable.ic_qr_scanner to R.string.scan_to_dismiss
                }
                IconAndText(icon, stringResource(text), MaterialTheme.typography.headlineSmall, iconSize = 32.dp)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BoxScope.TurningClock(scale: DesignScale) {
    val isTurning = remember { areAnimationsOn() }
    val now by frameMillis(isTurning)
    val color = MaterialTheme.colorScheme.primary
    Spacer(
        Modifier.matchParentSize().drawWithCache {
            val shape =
                wavyCircle(
                    size.center,
                    178.dp.toPx() * scale.factor,
                    amplitude = 9.dp.toPx() * scale.factor,
                    waves = 12
                )
            onDrawBehind {
                val turn = if (isTurning) now % TURN_MILLIS * 360f / TURN_MILLIS else 0f
                rotate(turn) { drawPath(shape, color) }
            }
        }
    )
    Text(
        text = clockTime(currentMillis()),
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = scale.text(112.dp),
            lineHeight = scale.text(112.dp)
        ),
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1
    )
}

@Composable
internal fun SnoozeButton(
    active: ActiveAlarm,
    onSnooze: () -> Unit,
    color: Color = MaterialTheme.colorScheme.surface,
    detailColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    BigButton(
        onClick = onSnooze,
        height = 72.dp,
        radius = 28.dp,
        color = color,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(painterResource(R.drawable.ic_snooze), null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.snooze_for, active.alarm.snooze.minutes),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
            active.snoozesLeft?.let {
                Text(
                    text = pluralStringResource(R.plurals.snoozes_left, it, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = detailColor
                )
            }
        }
    }
}

private const val TURN_MILLIS = 21_600L

@PreviewLightDark
@Composable
private fun RingPreview() {
    M3ClockTheme { RingScreen(ActiveAlarm(Alarm(label = "Work"), ringingSince = 0), onSnooze = {}, onStop = {}) }
}
