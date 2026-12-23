package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.annotation.RawRes
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.model.Tune
import java.io.IOException

/** Plays a sound in a loop, at the phone's alarm volume, and vibrates. */
class AlertPlayer(private val context: Context) {
    private val audioManager = context.getSystemService<AudioManager>()!!
    private val vibrator = context.getSystemService<Vibrator>()
    private var player: MediaPlayer? = null
    private var gain = 1f

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .build()

    /** Plays the first of these [sounds] that works. */
    fun play(sounds: List<Uri>, gain: Float) {
        this.gain = gain
        audioManager.requestAudioFocus(focus)
        playFirst(sounds)
    }

    private fun playFirst(sounds: List<Uri>) {
        player?.release()
        player = null
        val sound = sounds.firstOrNull() ?: return
        val others = sounds.drop(1)
        val newPlayer = MediaPlayer()
        player = newPlayer
        newPlayer.setAudioAttributes(attributes)
        newPlayer.isLooping = true
        newPlayer.setVolume(gain, gain)
        newPlayer.setOnPreparedListener { it.start() }
        newPlayer.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "Could not play $sound: $what, $extra")
            playFirst(others)
            true
        }
        try {
            newPlayer.setDataSource(context, sound)
            newPlayer.prepareAsync()
        } catch (e: IOException) {
            Log.w(TAG, "Could not open $sound", e)
            playFirst(others)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open $sound", e)
            playFirst(others)
        }
    }

    fun setGain(gain: Float) {
        this.gain = gain
        player?.setVolume(gain, gain)
    }

    fun vibrate(buzz: Buzz, isRepeated: Boolean) {
        val effect = VibrationEffect.createWaveform(buzz.timings, buzz.strengths, if (isRepeated) 0 else -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(effect, attributes)
        }
    }

    fun stop() {
        player?.release()
        player = null
        vibrator?.cancel()
        audioManager.abandonAudioFocusRequest(focus)
    }

    private companion object {
        const val TAG = "M3Clock"
    }
}

/** On and off, in milliseconds. */
private val Buzz.timings
    get() = when (this) {
        Buzz.Soft -> longArrayOf(90, 410)
        Buzz.Pulse -> longArrayOf(300, 300)
        Buzz.Heartbeat -> longArrayOf(110, 110, 200, 580)
        Buzz.Strong -> longArrayOf(850, 150)
    }

/** From 0 to 255. Phones that cannot change it only follow the [timings]. */
private val Buzz.strengths
    get() = when (this) {
        Buzz.Soft -> intArrayOf(90, 0)
        Buzz.Pulse -> intArrayOf(180, 0)
        Buzz.Heartbeat -> intArrayOf(130, 0, 255, 0)
        Buzz.Strong -> intArrayOf(255, 0)
    }

fun Sound.uri(context: Context): Uri = when (this) {
    is Sound.BuiltIn -> context.rawUri(tune.rawRes)
    is Sound.File -> SoundFiles(context).file(this).toUri()
}

internal fun Context.rawUri(@RawRes id: Int) = "android.resource://$packageName/$id".toUri()

@get:RawRes
private val Tune.rawRes
    get() = when (this) {
        Tune.Daybreak -> R.raw.sound_daybreak
        Tune.Tide -> R.raw.sound_tide
        Tune.Birdsong -> R.raw.sound_birdsong
        Tune.MusicBox -> R.raw.sound_music_box
        Tune.Marimba -> R.raw.sound_marimba
        Tune.Piano -> R.raw.sound_piano
        Tune.Pulse -> R.raw.sound_pulse
        Tune.LiftOff -> R.raw.sound_lift_off
        Tune.OldClock -> R.raw.sound_old_clock
        Tune.Digital -> R.raw.sound_digital
    }
