// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.ChangingIcon
import io.gitlab.kazualex.m3clock.ui.components.Page
import io.gitlab.kazualex.m3clock.ui.components.Segment
import io.gitlab.kazualex.m3clock.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3clock.ui.components.TitleAndSubtitle
import io.gitlab.kazualex.m3clock.ui.components.Unfolding
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlin.math.roundToInt

/** Sound, volume and vibration, of one alarm or of the new ones. */
@Composable
fun AlertScreen(
    title: String,
    alert: Alert,
    onChange: (Alert) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isChoosingSound by rememberSaveable { mutableStateOf(false) }
    val preview = rememberSoundPreview()
    fun open(isList: Boolean) {
        preview.stop()
        isChoosingSound = isList
    }

    AnimatedPages(isChoosingSound, modifier, transform = { _, isList -> slideThrough(isList) }) { isList ->
        BackHandler { if (isList) open(isList = false) else onClose() }
        if (isList) {
            SoundListScreen(alert, onChange, preview, onClose = { open(isList = false) })
        } else {
            AlertOptions(title, alert, preview, onChange, onOpenList = { open(isList = true) }, onClose)
        }
    }
}

@Composable
private fun AlertOptions(
    title: String,
    alert: Alert,
    preview: SoundPreview,
    onChange: (Alert) -> Unit,
    onOpenList: () -> Unit,
    onClose: () -> Unit
) {
    Page(title, onClose) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                SoundCard(alert, preview, onOpenList)
                Unfolding(alert.sound != null) {
                    Spacer(Modifier.height(12.dp))
                    VolumeCard(alert, preview, onChange = {
                        preview.alert = it
                        onChange(it)
                    })
                }
            }
            VibrationCard(alert, onChange, onBuzz = preview::buzz)
            Column {
                LimitsCard(alert, onChange)
                Unfolding(alert.isMute) {
                    Spacer(Modifier.height(12.dp))
                    MuteWarning()
                }
            }
        }
    }
}

@Composable
private fun SoundCard(alert: Alert, preview: SoundPreview, onOpen: () -> Unit) {
    val name = soundName(alert.sound)
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onOpen)
                    .heightIn(min = 88.dp)
                    .padding(start = 24.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sound), style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(painterResource(R.drawable.ic_chevron_right), null)
            }
            if (alert.sound != null) {
                val isPlaying = preview.playing != null
                val radius by animateDpAsState(if (isPlaying) 16.dp else 28.dp)
                Surface(
                    onClick = { if (isPlaying) preview.stop() else preview.play(alert) },
                    shape = RoundedCornerShape(radius),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp).semantics { role = Role.Button }
                ) {
                    ChangingIcon(
                        icon = if (isPlaying) R.drawable.ic_stop else R.drawable.ic_play,
                        contentDescription = playDescription(isPlaying, name),
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun playDescription(isPlaying: Boolean, name: String) =
    if (isPlaying) stringResource(R.string.stop_sound) else stringResource(R.string.play_sound, name)

@Composable
private fun VolumeCard(alert: Alert, preview: SoundPreview, onChange: (Alert) -> Unit) {
    val title = stringResource(R.string.volume)
    val slider = rememberSliderState(
        value = alert.volume.toFloat(),
        trackRange = Alert.VOLUMES.run { first.toFloat()..last.toFloat() }
    )
    OptionsCard {
        Row {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.percent, alert.volume), style = MaterialTheme.typography.bodyLarge)
        }
        Slider(
            state = slider,
            onValueChange = {
                val volume = (it / Alert.VOLUME_STEP).roundToInt() * Alert.VOLUME_STEP
                slider.value = volume.toFloat()
                if (volume != alert.volume) onChange(alert.copy(volume = volume))
            },
            modifier = Modifier.padding(vertical = 4.dp).semantics { contentDescription = title }
        )
        SwitchLine(
            title = stringResource(R.string.gradual_volume),
            subtitle = if (alert.isGradual) {
                stringResource(R.string.gradual_volume_on, alert.volume, riseText(alert.riseSeconds))
            } else {
                stringResource(R.string.gradual_volume_off)
            },
            checked = alert.isGradual,
            onChange = { onChange(alert.copy(isGradual = it)) }
        )
        Unfolding(alert.isGradual) {
            RiseCurve(alert, preview, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            SegmentedChoice(
                segments = Alert.RISE_SECONDS.map { Segment(it, riseText(it)) },
                selected = alert.riseSeconds,
                onSelect = { onChange(alert.copy(riseSeconds = it)) }
            )
        }
    }
}

@Composable
private fun riseText(seconds: Int) = if (seconds < 60) {
    stringResource(R.string.duration_seconds, seconds)
} else {
    stringResource(R.string.duration_minutes, seconds / 60)
}

@Composable
private fun VibrationCard(alert: Alert, onChange: (Alert) -> Unit, onBuzz: (Buzz) -> Unit) {
    OptionsCard {
        SwitchLine(
            title = stringResource(R.string.vibration),
            subtitle = stringResource(if (alert.vibrates) alert.buzz.nameRes else R.string.vibration_off),
            checked = alert.vibrates,
            onChange = {
                onChange(alert.copy(vibrates = it))
                if (it) onBuzz(alert.buzz)
            }
        )
        Unfolding(alert.vibrates) {
            BuzzChoice(
                selected = alert.buzz,
                onSelect = {
                    onChange(alert.copy(buzz = it))
                    onBuzz(it)
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun LimitsCard(alert: Alert, onChange: (Alert) -> Unit) {
    OptionsCard {
        SwitchLine(
            title = stringResource(R.string.ring_in_silent_mode),
            subtitle = stringResource(R.string.ring_in_silent_mode_text),
            checked = alert.ringsInSilentMode,
            onChange = { onChange(alert.copy(ringsInSilentMode = it)) }
        )
        Text(
            text = stringResource(R.string.stop_ringing_after),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
        )
        SegmentedChoice(
            segments = Alert.STOP_AFTER_MINUTES.map {
                if (it == null) {
                    Segment(null, stringResource(R.string.never))
                } else {
                    Segment(it, "$it", stringResource(R.string.duration_minutes, it))
                }
            },
            selected = alert.stopAfterMinutes,
            onSelect = { onChange(alert.copy(stopAfterMinutes = it)) }
        )
    }
}

@Composable
private fun MuteWarning() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_volume_off), null)
            Text(stringResource(R.string.mute_warning), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun OptionsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp), content = content)
    }
}

@Composable
private fun SwitchLine(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

@PreviewLightDark
@Composable
private fun AlertPreview() {
    M3ClockTheme { AlertScreen(stringResource(R.string.sound_and_vibration), Alert(), onChange = {}, onClose = {}) }
}
