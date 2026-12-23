package io.gitlab.kazualex.m3clock.ui.sound

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.ui.nameRes

val Alert.icon
    get() = when {
        sound != null -> R.drawable.ic_volume_up
        vibrates -> R.drawable.ic_vibration
        else -> R.drawable.ic_volume_off
    }

@Composable
fun soundName(sound: Sound?) = when (sound) {
    null -> stringResource(R.string.no_sound)
    is Sound.BuiltIn -> stringResource(sound.tune.nameRes)
    is Sound.File -> sound.name
}

/** "Daybreak, 70%, gradual". */
@Composable
fun alertText(alert: Alert) = when {
    alert.sound != null -> stringResource(
        if (alert.isGradual) R.string.sound_summary_gradual else R.string.sound_summary,
        soundName(alert.sound),
        alert.volume
    )

    alert.vibrates -> stringResource(R.string.vibration_only)

    else -> stringResource(R.string.no_sound_no_vibration)
}
