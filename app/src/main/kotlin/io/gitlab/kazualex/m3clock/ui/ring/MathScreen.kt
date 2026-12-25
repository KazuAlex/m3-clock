// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.MathSum
import io.gitlab.kazualex.m3clock.ui.WindowLayout
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.DeleteKey
import io.gitlab.kazualex.m3clock.ui.components.IconKey
import io.gitlab.kazualex.m3clock.ui.components.KEY_HEIGHT
import io.gitlab.kazualex.m3clock.ui.components.Keypad
import io.gitlab.kazualex.m3clock.ui.components.SpreadColumn
import io.gitlab.kazualex.m3clock.ui.tablet.COLUMN_WIDTH
import io.gitlab.kazualex.m3clock.ui.tablet.FullScreen
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.windowLayout
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val SumSaver = Saver<MathSum, String>({ Json.encodeToString(it) }, { Json.decodeFromString<MathSum>(it) })

/** Asks for the results of [count] sums, one after the other. */
@Composable
fun MathScreen(
    level: MathLevel,
    count: Int,
    onSolve: () -> Unit,
    modifier: Modifier = Modifier,
    nextSum: () -> MathSum = { MathSum.random(level) }
) {
    var sum by rememberSaveable(stateSaver = SumSaver) { mutableStateOf(nextSum()) }
    var solved by rememberSaveable { mutableIntStateOf(0) }
    var answer by rememberSaveable { mutableStateOf("") }
    var isWrong by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }

    fun check() {
        when {
            answer.toIntOrNull() != sum.result -> {
                isWrong = true
                scope.launch { shake.animateTo(0f, SHAKE) }
            }

            solved + 1 == count -> onSolve()

            else -> {
                solved++
                sum = nextSum()
                answer = ""
            }
        }
    }

    val layout = windowLayout()
    val header = @Composable { modifier: Modifier ->
        Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text(
                text = stringResource(R.string.do_the_math),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            val message = when {
                isWrong -> R.string.wrong_answer
                solved > 0 && answer.isEmpty() -> R.string.right_answer
                else -> R.string.solve_this
            }
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            if (count > 1) Progress(solved, count, Modifier.padding(top = 20.dp))
        }
    }
    val card = @Composable {
        SumCard(sum, answer, isWrong, Modifier.graphicsLayer { translationX = shake.value * density })
    }
    val keypad = @Composable {
        Keypad(
            keyHeight = if (layout.isTablet) 104.dp else KEY_HEIGHT,
            onDigit = {
                answer = ((if (isWrong) "" else answer) + it).take(MAX_DIGITS)
                isWrong = false
            },
            bottomStart = {
                DeleteKey(
                    onClick = {
                        answer = answer.dropLast(1)
                        isWrong = false
                    },
                    modifier = it
                )
            },
            bottomEnd = {
                val color = MaterialTheme.colorScheme.primary
                IconKey(R.drawable.ic_check, stringResource(R.string.check_answer), ::check, it, color)
            }
        )
    }
    val background = modifier.background(MaterialTheme.colorScheme.surface)
    if (layout.isTablet) {
        FullScreen(
            isWide = layout == WindowLayout.WideTablet,
            first = {
                Column(Modifier.widthIn(max = COLUMN_WIDTH), verticalArrangement = Arrangement.spacedBy(48.dp)) {
                    header(Modifier)
                    card()
                }
            },
            modifier = background,
            second = keypad
        )
    } else {
        SpreadColumn(background.safeDrawingPadding()) {
            header(Modifier.padding(top = 24.dp))
            card()
            keypad()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Progress(solved: Int, count: Int, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        repeat(count) { index ->
            val target = MaterialTheme.colorScheme.run {
                when {
                    index < solved -> primary
                    index == solved -> inversePrimary
                    else -> surfaceContainerHighest
                }
            }
            val color by animateColorAsState(target)
            Box(Modifier.weight(1f).height(8.dp).background(color, RoundedCornerShape(4.dp)))
        }
        Text(
            text = stringResource(R.string.sum_progress, solved + 1, count),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun SumCard(sum: MathSum, answer: String, isWrong: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AnimatedPages(sum, contentAlignment = Alignment.Center) {
                Text(it.text, style = MaterialTheme.typography.displayLarge, maxLines = 1)
            }
            val answerColor by animateColorAsState(
                MaterialTheme.colorScheme.run { if (isWrong) errorContainer else surface }
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = answerColor,
                contentColor = MaterialTheme.colorScheme.run { if (isWrong) onErrorContainer else onSurface }
            ) {
                Box(Modifier.widthIn(min = 160.dp).height(72.dp), contentAlignment = Alignment.Center) {
                    Text(answer.ifEmpty { "?" }, style = MaterialTheme.typography.displayMedium, maxLines = 1)
                }
            }
        }
    }
}

private const val MAX_DIGITS = 3

/** Like a head that says no, in dp. */
private val SHAKE = keyframes {
    durationMillis = 320
    -12f at 50
    12f at 120
    -8f at 190
    6f at 250
}

@PreviewLightDark
@Composable
private fun MathPreview() {
    M3ClockTheme { MathScreen(MathLevel.Medium, count = 3, onSolve = {}) }
}
