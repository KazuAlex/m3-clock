// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import kotlin.math.pow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How an alarm sounds and feels. */
@Serializable
data class Alert(
    /** Null when the alarm makes no sound. */
    val sound: Sound? = Sound.Default,
    /** In percent of the phone's own alarm volume. */
    val volume: Int = 70,
    val isGradual: Boolean = true,
    /** How long the volume takes to rise when it [isGradual]. */
    val riseSeconds: Int = 60,
    val vibrates: Boolean = true,
    val buzz: Buzz = Buzz.Pulse,
    /** Whether the sound also plays in silent mode and during Do Not Disturb. */
    val ringsInSilentMode: Boolean = true,
    /** Null when it rings until it is dismissed. */
    val stopAfterMinutes: Int? = 10
) {
    val isMute get() = sound == null && !vibrates

    /** How much of the phone's alarm volume to use, from 0 to 1, once it has been ringing for [elapsed]. */
    fun gainAt(elapsed: Long, rise: Long = riseSeconds * SECOND): Float {
        // Closer to what the ear hears than a straight line.
        val full = (volume / 100f).pow(1.6f)
        val progress = if (isGradual) (elapsed.toFloat() / rise).coerceIn(0f, 1f) else 1f
        return full * (FIRST_GAIN + (1 - FIRST_GAIN) * progress)
    }

    companion object {
        val VOLUMES = 5..100
        const val VOLUME_STEP = 5
        val RISE_SECONDS = listOf(15, 30, 60, 300, 600)
        val STOP_AFTER_MINUTES = listOf(5, 10, 20, 30, null)
        private const val FIRST_GAIN = 0.03f
    }
}

@Serializable
sealed interface Sound {
    /** The alarm sound of the phone's settings. */
    @Serializable
    @SerialName("default")
    data object Default : Sound

    /** One of the alarm sounds that come with the phone. */
    @Serializable
    @SerialName("phone")
    data class Phone(val uri: String, val name: String) : Sound

    /** An audio file of the user, copied into the app under this [id]. */
    @Serializable
    @SerialName("file")
    data class File(val id: String, val name: String) : Sound
}

/** How the phone vibrates. */
enum class Buzz { Soft, Pulse, Heartbeat, Strong }

internal const val SECOND = 1_000L
