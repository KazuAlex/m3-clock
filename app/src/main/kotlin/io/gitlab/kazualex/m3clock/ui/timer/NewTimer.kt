// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.TIMER_DIGITS
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.model.timerDigitsToMillis
import io.gitlab.kazualex.m3clock.ui.WindowLayout
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.DeleteKey
import io.gitlab.kazualex.m3clock.ui.components.DigitKey
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.KEY_HEIGHT
import io.gitlab.kazualex.m3clock.ui.components.Keypad
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.windowLayout

@Composable
internal fun NewTimer(onStart: (duration: Long, preset: TimerPreset?) -> Unit, modifier: Modifier = Modifier) {
    var digits by rememberSaveable { mutableStateOf("") }
    var preset by rememberSaveable { mutableStateOf<TimerPreset?>(null) }

    val layout = windowLayout()
    val isAlwaysShown = layout == WindowLayout.WideTablet

    fun type(newDigits: String) {
        digits = newDigits.trimStart('0').take(TIMER_DIGITS)
        preset = null
    }

    BoxWithConstraints(modifier) {
        // On a small tablet, the button must remain visible under the keys.
        val keyHeight =
            if (layout.isTablet) ((maxHeight - AROUND_KEYS) / 4).coerceIn(48.dp, KEY_HEIGHT) else KEY_HEIGHT
        SpreadColumn {
            TypedTime(digits)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerPreset.entries.forEach {
                    SuggestionChip(
                        onClick = {
                            digits = "${it.minutes}00"
                            preset = it
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    R.string.preset_with_minutes,
                                    stringResource(it.nameRes),
                                    it.minutes
                                ),
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 10.sp,
                                    maxFontSize = MaterialTheme.typography.labelLarge.fontSize
                                )
                            )
                        }
                    )
                }
            }
            Keypad(
                keyHeight = keyHeight,
                onDigit = { type(digits + it) },
                bottomStart = { DigitKey("00", onClick = { type(digits + "00") }, modifier = it) },
                bottomEnd = { DeleteKey(onClick = { type(digits.dropLast(1)) }, modifier = it) }
            )
            BigButton(
                onClick = {
                    onStart(timerDigitsToMillis(digits), preset)
                    // The keypad remains next to the timers, ready for another one.
                    if (isAlwaysShown) type("")
                },
                height = 72.dp,
                enabled = timerDigitsToMillis(digits) > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconAndText(R.drawable.ic_play, stringResource(R.string.start), MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** The height of everything but the keys. */
private val AROUND_KEYS = 260.dp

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

@PreviewLightDark
@Composable
private fun NewTimerPreview() {
    M3ClockTheme { Surface { NewTimer(onStart = { _, _ -> }) } }
}
