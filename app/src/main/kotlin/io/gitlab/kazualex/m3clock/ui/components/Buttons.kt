// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R

@Composable
fun BigButton(
    onClick: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier,
    radius: Dp = height / 2,
    color: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = contentColorFor(color),
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        enabled = enabled,
        shape = RoundedCornerShape(radius),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.outline
        ),
        contentPadding = PaddingValues(horizontal = 8.dp),
        content = content
    )
}

/** Both at the same place in a [BigButton], centered together. */
@Composable
internal fun RowScope.IconAndText(@DrawableRes icon: Int, text: String, style: TextStyle, iconSize: Dp = 28.dp) {
    ChangingIcon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
    Spacer(Modifier.width(12.dp))
    Text(
        text = text,
        style = style,
        maxLines = 1,
        // Some languages have long words for small buttons.
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize)
    )
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    BigButton(onClick, height = 56.dp, modifier = modifier.fillMaxWidth(), enabled = enabled) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** The three buttons under the stopwatch. */
@Composable
fun ControlButtons(
    isRunning: Boolean,
    action: String,
    resetDescription: String,
    onReset: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    lastButton: @Composable (modifier: Modifier) -> Unit
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SideButton(onClick = onReset, modifier = Modifier.weight(1f)) {
            Icon(painterResource(R.drawable.ic_replay), resetDescription, Modifier.size(32.dp))
        }
        BigButton(onClick = onToggle, height = CONTROL_HEIGHT, modifier = Modifier.weight(2f)) {
            IconAndText(
                icon = if (isRunning) R.drawable.ic_pause else R.drawable.ic_play,
                text = action,
                style = MaterialTheme.typography.headlineSmall,
                iconSize = 32.dp
            )
        }
        lastButton(Modifier.weight(1f))
    }
}

@Composable
fun SideButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    BigButton(
        onClick = onClick,
        height = CONTROL_HEIGHT,
        modifier = modifier,
        radius = 28.dp,
        color = MaterialTheme.colorScheme.secondaryContainer,
        content = content
    )
}

private val CONTROL_HEIGHT = 96.dp

/** Digits 1 to 9, then a last row made of [bottomStart], 0 and [bottomEnd]. */
@Composable
fun Keypad(
    onDigit: (Char) -> Unit,
    bottomStart: @Composable (modifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: Dp = KEY_HEIGHT,
    bottomEnd: @Composable (modifier: Modifier) -> Unit
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789").forEach { digits ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                digits.forEach {
                    DigitKey("$it", onClick = { onDigit(it) }, modifier = Modifier.weight(1f).height(keyHeight))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bottomStart(Modifier.weight(1f).height(keyHeight))
            DigitKey("0", onClick = { onDigit('0') }, modifier = Modifier.weight(1f).height(keyHeight))
            bottomEnd(Modifier.weight(1f).height(keyHeight))
        }
    }
}

@Composable
fun DigitKey(digits: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BigButton(
        onClick = onClick,
        height = KEY_HEIGHT,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Text(digits, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
fun IconKey(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondaryContainer
) {
    BigButton(onClick = onClick, height = KEY_HEIGHT, modifier = modifier, color = color) {
        Icon(painterResource(icon), description, Modifier.size(28.dp))
    }
}

@Composable
fun DeleteKey(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconKey(R.drawable.ic_backspace, stringResource(R.string.delete_digit), onClick, modifier)
}

internal val KEY_HEIGHT = 80.dp
