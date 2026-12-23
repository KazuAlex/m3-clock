// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Sound

val Alert.icon
    get() = when {
        sound != null -> R.drawable.ic_volume_up
        vibrates -> R.drawable.ic_vibration
        else -> R.drawable.ic_volume_off
    }

@Composable
internal fun defaultPhoneSound(): Sound.Phone? {
    val sounds = LocalContext.current.clockApplication.phoneSounds
    return remember(sounds) { sounds.default }
}

@Composable
fun soundName(sound: Sound?) = when (sound) {
    null -> stringResource(R.string.no_sound)
    is Sound.Phone -> sound.name
    Sound.Default -> defaultPhoneSound()?.name ?: stringResource(R.string.choose_sound)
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
