// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import androidx.compose.runtime.saveable.Saver
import io.gitlab.kazualex.m3clock.model.Alarm
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal sealed interface Screen {
    @Serializable
    data object Splash : Screen

    /** The tabs. */
    @Serializable
    data object Home : Screen

    @Serializable
    data object Settings : Screen

    @Serializable
    data object AddCity : Screen

    /** The editor, opened on this [alarm]. */
    @Serializable
    data class Edit(val alarm: Alarm) : Screen
}

internal val ScreenSaver =
    Saver<Screen, String>({ Json.encodeToString(it) }, { Json.decodeFromString<Screen>(it) })
