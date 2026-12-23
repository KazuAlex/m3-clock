package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import io.gitlab.kazualex.m3clock.R
import java.io.IOException

/** Plays the phone's alarm sound in a loop, and vibrates. */
class RingPlayer(private val context: Context) {
    private val audioManager = context.getSystemService<AudioManager>()!!
    private val vibrator = context.getSystemService<Vibrator>()
    private var player: MediaPlayer? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .build()

    fun start() {
        if (player != null) return
        audioManager.requestAudioFocus(focus)
        val fallback = "android.resource://${context.packageName}/${R.raw.alarm_fallback}".toUri()
        // The chosen sound can be missing, or unreadable until the phone is first unlocked.
        val chosen = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        if (chosen == null || !play(chosen, onFailure = { play(fallback) })) play(fallback)
        vibrate()
    }

    private fun play(sound: Uri, onFailure: () -> Unit = {}): Boolean {
        player?.release()
        val newPlayer = MediaPlayer()
        player = newPlayer
        newPlayer.setAudioAttributes(attributes)
        newPlayer.isLooping = true
        newPlayer.setOnPreparedListener { it.start() }
        newPlayer.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "Could not play $sound: $what, $extra")
            onFailure()
            true
        }
        return try {
            newPlayer.setDataSource(context, sound)
            newPlayer.prepareAsync()
            true
        } catch (e: IOException) {
            Log.w(TAG, "Could not open $sound", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open $sound", e)
            false
        }
    }

    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(VIBRATION, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(effect, attributes)
        }
    }

    fun stop() {
        if (player == null) return
        player?.release()
        player = null
        vibrator?.cancel()
        audioManager.abandonAudioFocusRequest(focus)
    }

    private companion object {
        const val TAG = "M3Clock"
        val VIBRATION = longArrayOf(0, 500, 500)
    }
}
