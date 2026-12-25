// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import androidx.core.content.getSystemService
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.SECOND
import io.gitlab.kazualex.m3clock.model.Sound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Makes the phone ring for the alarm or the timers that are due. */
class Ringer(private val context: Context, private val scope: CoroutineScope) {
    private val player = AlertPlayer(context)
    private val fallback = context.rawUri(R.raw.alarm_fallback)
    private var rise: Job? = null

    /** What rings, and since when. The timers are one and the same: a second one does not start the sound again. */
    private var current: Pair<Int?, Long>? = null

    /** Can be called again at any time: what already rings goes on. */
    fun follow(state: AppState) {
        val active = state.ringingAlarm
        if (!state.isRinging) return stop()
        val since = active?.ringingSince ?: 0
        val next = active?.alarm?.id to since
        if (next == current) return
        stop()
        current = next
        if (active != null) ring(active.alarm.alert, since) else ringForTimer()
    }

    private fun ring(alert: Alert, since: Long) {
        if (alert.vibrates) player.vibrate(alert.buzz, isRepeated = true)
        val sound = alert.sound ?: return
        if (!alert.ringsInSilentMode && isPhoneSilent()) return
        // The sound can be missing, on a new phone for example.
        val files = SoundFiles(context)
        val sounds = files.sourcesOf(sound) + files.sourcesOf(Sound.Default) + fallback
        fun gain() = alert.gainAt(System.currentTimeMillis() - since)
        player.play(sounds, gain())
        if (!alert.isGradual) return
        rise = scope.launch {
            while (System.currentTimeMillis() - since < alert.riseSeconds * SECOND) {
                delay(RISE_STEP)
                player.setGain(gain())
            }
        }
    }

    private fun ringForTimer() {
        // The phone's sound can be missing, or unreadable until the phone is first unlocked.
        val chosen = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        player.play(listOfNotNull(chosen, fallback), gain = 1f)
        player.vibrate(Buzz.Pulse, isRepeated = true)
    }

    private fun isPhoneSilent(): Boolean {
        val ringerMode = context.getSystemService<AudioManager>()!!.ringerMode
        val filter = context.getSystemService<NotificationManager>()!!.currentInterruptionFilter
        val isDisturbable = filter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        return ringerMode != AudioManager.RINGER_MODE_NORMAL || !isDisturbable
    }

    fun stop() {
        if (current == null) return
        current = null
        rise?.cancel()
        player.stop()
    }

    private companion object {
        const val RISE_STEP = 100L
    }
}
