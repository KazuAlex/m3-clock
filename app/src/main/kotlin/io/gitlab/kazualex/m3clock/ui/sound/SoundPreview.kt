// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.sound

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.system.AlertPlayer
import io.gitlab.kazualex.m3clock.system.SoundFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Plays the sound of an alarm for a few seconds, with a volume that rises faster than for real. */
@Stable
class SoundPreview(private val context: Context, private val scope: CoroutineScope) {
    private val player = AlertPlayer(context)
    private var job: Job? = null

    var playing by mutableStateOf<Sound?>(null)
        private set
    var startedAt by mutableLongStateOf(0)
        private set

    /** Can be changed while it plays. */
    var alert = Alert()

    fun play(alert: Alert) {
        stop()
        val sound = alert.sound ?: return
        this.alert = alert
        playing = sound
        startedAt = System.currentTimeMillis()
        player.play(SoundFiles(context).sourcesOf(sound), gain())
        job = scope.launch {
            repeat((LENGTH / STEP).toInt()) {
                delay(STEP)
                player.setGain(gain())
            }
            stop()
        }
    }

    private fun gain() = alert.gainAt(System.currentTimeMillis() - startedAt, RISE)

    fun buzz(buzz: Buzz) = player.vibrate(buzz, isRepeated = false)

    fun stop() {
        job?.cancel()
        playing = null
        player.stop()
    }

    companion object {
        const val RISE = 6_000L
        private const val LENGTH = 10_000L
        private const val STEP = 50L
    }
}

@Composable
fun rememberSoundPreview(): SoundPreview {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = remember(context, scope) { SoundPreview(context, scope) }
    LifecycleStartEffect(preview) { onStopOrDispose { preview.stop() } }
    return preview
}
