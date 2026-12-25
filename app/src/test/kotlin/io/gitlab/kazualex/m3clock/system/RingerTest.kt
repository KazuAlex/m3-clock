// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Vibrator
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.IOException
import kotlinx.coroutines.test.TestScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

@RunWith(AndroidJUnit4::class)
class RingerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val vibrator = shadowOf(context.getSystemService<Vibrator>())
    private val ringer = Ringer(context, TestScope())
    private val players = mutableListOf<MediaPlayer>()
    private val neon = FakePhoneSounds.sound("Neon")
    private val argon = FakePhoneSounds.sound("Argon")

    @Before
    fun setUp() {
        FakePhoneSounds.install()
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(1_000, 0) }
        ShadowMediaPlayer.setCreateListener { player, _ -> players += player }
    }

    @After
    fun tearDown() = ShadowMediaPlayer.resetStaticState()

    private fun sourceOf(sound: Sound.Phone) = DataSource.toDataSource(context, sound.uri.toUri())

    private val fallback get() = DataSource.toDataSource(context, context.rawUri(R.raw.alarm_fallback))

    private fun ringing(alert: Alert, id: Int = 1, since: Long = System.currentTimeMillis()) =
        AppState().ring(Alarm(id, alert = alert), since)

    private val playing get() = players.lastOrNull()?.let { shadowOf(it).dataSource }

    @Test
    fun alarm_playsItsSoundAndVibrates() {
        ringer.follow(ringing(Alert(neon, volume = 100, isGradual = false, buzz = Buzz.Strong)))
        assertEquals(sourceOf(neon), playing)
        assertEquals(1f, shadowOf(players.single()).leftVolume, 0.001f)
        assertTrue(players.single().isLooping)
        assertEquals(listOf(850L, 150L), vibrator.pattern.toList())
        assertEquals("again and again", 0, vibrator.repeat)

        ringer.stop()
        assertTrue(vibrator.isCancelled)
    }

    @Test
    fun followingTheSameAlarm_doesNotStartAgain() {
        val state = ringing(Alert())
        repeat(3) { ringer.follow(state) }
        assertEquals(1, players.size)
        ringer.follow(ringing(Alert(argon), id = 2))
        assertEquals(sourceOf(argon), playing)
    }

    @Test
    fun gradualVolume_goesOnWhereItWasAfterARestart() {
        val since = System.currentTimeMillis() - 30_000
        ringer.follow(ringing(Alert(volume = 100, riseSeconds = 60), since = since))
        assertEquals(0.515f, shadowOf(players.single()).leftVolume, 0.01f)
    }

    @Test
    fun missingFile_isReplaced() {
        ringer.follow(ringing(Alert(Sound.File("gone", "My song"))))
        assertEquals("by the default sound", sourceOf(argon), playing)
    }

    @Test
    fun unreadableSounds_areReplacedByTheOneOfTheApp() {
        listOf(neon, argon).forEach { ShadowMediaPlayer.addException(sourceOf(it), IOException("locked")) }
        ringer.follow(ringing(Alert(neon)))
        assertEquals(fallback, playing)
    }

    @Test
    fun silentMode_isIgnoredOrFollowed() {
        context.getSystemService<AudioManager>()!!.ringerMode = AudioManager.RINGER_MODE_SILENT
        ringer.follow(ringing(Alert(ringsInSilentMode = false)))
        assertEquals(0, players.size)
        assertTrue("it still vibrates", vibrator.isVibrating)
        ringer.follow(ringing(Alert(ringsInSilentMode = true), id = 2))
        assertEquals(1, players.size)
    }

    @Test
    fun doNotDisturb_isFollowed() {
        shadowOf(context.getSystemService<NotificationManager>()).setNotificationPolicyAccessGranted(true)
        context.getSystemService<NotificationManager>()!!
            .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        ringer.follow(ringing(Alert(ringsInSilentMode = false)))
        assertEquals(0, players.size)
    }

    @Test
    fun withoutSound_onlyVibrates() {
        ringer.follow(ringing(Alert(sound = null)))
        assertEquals(0, players.size)
        assertTrue(vibrator.isVibrating)
    }

    @Test
    fun withoutVibration_onlySounds() {
        ringer.follow(ringing(Alert(vibrates = false)))
        assertEquals(1, players.size)
        assertFalse(vibrator.isVibrating)
    }

    @Test
    fun timer_soundsEvenWithoutAPhoneSound() {
        ringer.follow(AppState(timers = listOf(CountdownTimer(phase = CountdownTimer.Phase.Done, ringingSince = 1))))
        assertEquals(fallback, playing)
        assertTrue(vibrator.isVibrating)
    }

    @Test
    fun secondTimer_doesNotStartTheSoundAgain() {
        val first = CountdownTimer(id = 1, phase = CountdownTimer.Phase.Done, ringingSince = 1)
        val second = first.copy(id = 2, ringingSince = 2)
        ringer.follow(AppState(timers = listOf(first)))
        ringer.follow(AppState(timers = listOf(second, first)))
        ringer.follow(AppState(timers = listOf(second)))
        assertEquals(1, players.size)
        assertTrue(vibrator.isVibrating)

        ringer.follow(AppState())
        assertFalse(vibrator.isVibrating)
    }
}
