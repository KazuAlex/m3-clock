package io.gitlab.kazualex.m3clock.ui.sound

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.model.Tune
import io.gitlab.kazualex.m3clock.ui.AppRobot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowMediaPlayer

@RunWith(AndroidJUnit4::class)
class AlertScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() = ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(1_000, 0) }

    @After
    fun tearDown() = ShadowMediaPlayer.resetStaticState()

    private fun openSoundOf(alert: Alert): AppRobot {
        val app = AppRobot(rule, AppState(listOf(Alarm(1, 6, 45, alert = alert))))
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.scrollAndClick("Sound")
        return app
    }

    @Test
    fun soundVolumeAndVibration_areSavedWithTheAlarm() {
        val app = openSoundOf(Alert())
        app.click("Daybreak")
        app.scrollAndClick("Piano")
        app.click(R.string.back)
        rule.onNodeWithContentDescription("Volume").performSemanticsAction(SemanticsActions.SetProgress) { it(42f) }
        app.scrollAndClick("15 s")
        app.scrollAndClick("Heartbeat")
        app.scrollAndClick("Ring in silent mode")
        app.scrollAndClick("Never")
        app.click(R.string.back)
        rule.onNodeWithText("Piano, 40%, gradual").assertExists()
        app.click(R.string.save)

        val expected = Alert(
            sound = Sound.BuiltIn(Tune.Piano),
            volume = 40,
            riseSeconds = 15,
            buzz = Buzz.Heartbeat,
            ringsInSilentMode = false,
            stopAfterMinutes = null
        )
        assertEquals(expected, app.state.alarms.single().alert)
    }

    @Test
    fun muteAlarm_isWarnedAbout() {
        val app = openSoundOf(Alert(sound = null))
        rule.onNodeWithText("Volume").assertDoesNotExist()
        rule.onNodeWithText("will not wake you", substring = true).assertDoesNotExist()
        app.scrollAndClick("Vibration")
        rule.onNodeWithText("will not wake you", substring = true).performScrollTo().assertIsDisplayed()
        app.click(R.string.back)
        rule.onNodeWithText("No sound, no vibration").assertExists()
    }

    @Test
    fun sound_isHeardWithoutBeingChosen() {
        val app = openSoundOf(Alert())
        app.click("Daybreak")
        app.scrollAndClick("Play Marimba")
        rule.onNodeWithContentDescription("Stop the sound").assertExists()
        app.click("Stop the sound")
        rule.onNodeWithContentDescription("Stop the sound").assertDoesNotExist()
        app.button("Daybreak").assertIsSelected()
    }

    @Test
    fun sound_stopsByItselfAndWhenLeaving() {
        val app = openSoundOf(Alert())
        app.click("Play Daybreak")
        rule.onNodeWithContentDescription("Stop the sound").assertExists()
        rule.mainClock.advanceTimeBy(11_000)
        rule.onNodeWithContentDescription("Stop the sound").assertDoesNotExist()

        app.click("Play Daybreak")
        app.click("Daybreak")
        rule.onNodeWithContentDescription("Stop the sound").assertDoesNotExist()
    }

    @Test
    fun defaultSound_isGivenToNewAlarmsOnly() {
        val app = AppRobot(rule, AppState(listOf(Alarm(1, 6, 45))))
        app.click(R.string.settings)
        app.scrollAndClick("Default alarm sound")
        app.scrollAndClick("Strong")
        app.click(R.string.back)
        app.click(R.string.back)
        app.click(R.string.add_alarm)
        app.click(R.string.save)
        assertEquals(listOf(Buzz.Pulse, Buzz.Strong), app.state.alarms.sortedBy { it.id }.map { it.alert.buzz })
    }
}
