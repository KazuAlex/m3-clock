// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.bedtime

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Bedtime
import io.gitlab.kazualex.m3clock.ui.components.DayPicker
import io.gitlab.kazualex.m3clock.ui.components.DesignScale
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.components.SwitchRow
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.formatDuration
import io.gitlab.kazualex.m3clock.ui.formatTime
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

@Composable
fun BedtimeScreen(
    bedtime: Bedtime,
    canSetDoNotDisturb: Boolean,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    onNeedDoNotDisturb: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpreadColumn(modifier) {
        SleepRing(bedtime)
        BedtimeSettings(bedtime, canSetDoNotDisturb, onChange, onNeedNotifications, onNeedDoNotDisturb)
        Spacer(Modifier.height(4.dp))
    }
}

/** The times, the days and the options. */
@Composable
internal fun ColumnScope.BedtimeSettings(
    bedtime: Bedtime,
    canSetDoNotDisturb: Boolean,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    onNeedDoNotDisturb: () -> Unit
) {
    fun change(newBedtime: Bedtime.() -> Bedtime) =
        onChange { now, zone -> withBedtime(this.bedtime.newBedtime(), now, zone) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeCard(
            label = stringResource(R.string.tab_bedtime),
            minutes = bedtime.bed,
            onStep = { change { copy(bed = Math.floorMod(bed + it, Bedtime.DAY_MINUTES)) } },
            modifier = Modifier.weight(1f)
        )
        TimeCard(
            label = stringResource(R.string.wake_up),
            minutes = bedtime.wake,
            onStep = { change { copy(wake = Math.floorMod(wake + it, Bedtime.DAY_MINUTES)) } },
            modifier = Modifier.weight(1f)
        )
    }
    DayPicker(
        days = bedtime.nights,
        onChange = { change { copy(nights = it) } },
        selectedColor = MaterialTheme.colorScheme.tertiary
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SwitchRow(
            icon = R.drawable.ic_notifications,
            title = stringResource(R.string.bedtime_reminder),
            subtitle = stringResource(R.string.bedtime_reminder_text),
            checked = bedtime.reminder,
            onChange = {
                if (it) onNeedNotifications()
                change { copy(reminder = it) }
            },
            shape = groupShape(0, 2)
        )
        SwitchRow(
            icon = R.drawable.ic_do_not_disturb,
            title = stringResource(R.string.do_not_disturb),
            subtitle = stringResource(R.string.do_not_disturb_text),
            checked = bedtime.doNotDisturb && canSetDoNotDisturb,
            onChange = {
                if (it && !canSetDoNotDisturb) onNeedDoNotDisturb()
                change { copy(doNotDisturb = it) }
            },
            shape = groupShape(1, 2)
        )
    }
}

/** The night on a 24 hour dial, with midnight at the top. */
@Composable
internal fun SleepRing(bedtime: Bedtime, modifier: Modifier = Modifier, maxScale: Float = 1f) {
    ScaledBox(236.dp, modifier, maxScale) { NightDial(bedtime, it) }
}

@Composable
private fun BoxScope.NightDial(bedtime: Bedtime, scale: DesignScale) {
    val dayColor = MaterialTheme.colorScheme.tertiaryContainer
    val nightColor = MaterialTheme.colorScheme.tertiary
    // Always along the shortest way, also through midnight.
    val lastStart = remember { mutableFloatStateOf(bedtime.bed / MINUTES_PER_DEGREE) }
    val start = remember(bedtime.bed) {
        val turn = bedtime.bed / MINUTES_PER_DEGREE - lastStart.floatValue
        (lastStart.floatValue + (turn + 180).mod(360f) - 180).also { lastStart.floatValue = it }
    }
    val startAngle by animateFloatAsState(start)
    val sweep by animateFloatAsState(bedtime.duration / MINUTES_PER_DEGREE)
    Canvas(Modifier.matchParentSize()) {
        val radius = 104.dp.toPx() * scale.factor
        val width = 24.dp.toPx() * scale.factor
        drawCircle(dayColor, radius, style = Stroke(width))
        drawArc(
            color = nightColor,
            startAngle = startAngle - 90,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width, cap = StrokeCap.Round)
        )
    }
    val hourStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = scale.text(12.dp),
        fontWeight = FontWeight.Medium
    )
    val inset = 32.dp * scale.factor
    listOf(
        "00" to Alignment.TopCenter,
        "06" to Alignment.CenterEnd,
        "12" to Alignment.BottomCenter,
        "18" to Alignment.CenterStart
    ).forEach { (hour, place) -> Text(hour, style = hourStyle, modifier = Modifier.align(place).padding(inset)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            formatDuration(bedtime.duration),
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = scale.text(32.dp))
        )
        Text(
            text = stringResource(R.string.of_sleep),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = scale.text(14.dp)),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimeCard(label: String, minutes: Int, onStep: (minutes: Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(formatTime(minutes), style = MaterialTheme.typography.displayMedium, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StepButton(R.drawable.ic_remove, stringResource(R.string.minutes_earlier, label)) {
                    onStep(-Bedtime.STEP_MINUTES)
                }
                StepButton(R.drawable.ic_add, stringResource(R.string.minutes_later, label)) {
                    onStep(Bedtime.STEP_MINUTES)
                }
            }
        }
    }
}

@Composable
private fun StepButton(icon: Int, description: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(width = 56.dp, height = 48.dp).padding(vertical = 4.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    ) {
        Icon(painterResource(icon), description)
    }
}

private const val MINUTES_PER_DEGREE = Bedtime.DAY_MINUTES / 360f

@PreviewLightDark
@Composable
private fun BedtimePreview() {
    M3ClockTheme {
        Surface {
            BedtimeScreen(
                bedtime = Bedtime(),
                canSetDoNotDisturb = true,
                onChange = {},
                onNeedNotifications = {},
                onNeedDoNotDisturb = {}
            )
        }
    }
}
