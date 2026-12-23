package io.gitlab.kazualex.m3clock.system

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Vibrator
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.model.Tune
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
    private val sources = mutableListOf<DataSource>()
    private val players = mutableListOf<MediaPlayer>()

    @Before
    fun setUp() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(1_000, 0) }
        ShadowMediaPlayer.setCreateListener { player, _ -> players += player }
    }

    @After
    fun tearDown() = ShadowMediaPlayer.resetStaticState()

    private fun sourceOf(sound: Sound) = DataSource.toDataSource(context, sound.uri(context))

    private fun ringing(alert: Alert, id: Int = 1, since: Long = System.currentTimeMillis()) =
        AppState().ring(Alarm(id, alert = alert), since)

    private val playing get() = players.lastOrNull()?.let { shadowOf(it).dataSource }

    @Test
    fun alarm_playsItsSoundAndVibrates() {
        ringer.follow(ringing(Alert(Sound.BuiltIn(Tune.Piano), volume = 100, isGradual = false, buzz = Buzz.Strong)))
        assertEquals(sourceOf(Sound.BuiltIn(Tune.Piano)), playing)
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
        ringer.follow(ringing(Alert(Sound.BuiltIn(Tune.Tide)), id = 2))
        assertEquals(sourceOf(Sound.BuiltIn(Tune.Tide)), playing)
    }

    @Test
    fun gradualVolume_goesOnWhereItWasAfterARestart() {
        val since = System.currentTimeMillis() - 30_000
        ringer.follow(ringing(Alert(volume = 100, riseSeconds = 60), since = since))
        assertEquals(0.515f, shadowOf(players.single()).leftVolume, 0.01f)
    }

    @Test
    fun missingFile_isReplaced() {
        val file = Sound.File("gone", "My song")
        ShadowMediaPlayer.addException(sourceOf(file), IOException("missing"))
        ringer.follow(ringing(Alert(file)))
        assertEquals(sourceOf(Sound.BuiltIn(Tune.Daybreak)), playing)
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
        ringer.follow(AppState(timer = CountdownTimer(phase = CountdownTimer.Phase.Done, ringingSince = 1)))
        assertEquals(DataSource.toDataSource(context, context.rawUri(R.raw.sound_digital)), playing)
        assertTrue(vibrator.isVibrating)
    }
}
