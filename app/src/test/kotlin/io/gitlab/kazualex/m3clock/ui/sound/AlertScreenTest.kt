// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.sound

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.system.FakePhoneSounds
import io.gitlab.kazualex.m3clock.ui.AppRobot
import io.gitlab.kazualex.m3clock.ui.tablet.TABLET
import io.gitlab.kazualex.m3clock.ui.tablet.TALL
import io.gitlab.kazualex.m3clock.ui.tablet.isLeftOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer

@RunWith(AndroidJUnit4::class)
class AlertScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        FakePhoneSounds.install()
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(1_000, 0) }
    }

    @After
    fun tearDown() = ShadowMediaPlayer.resetStaticState()

    private fun openSoundOf(alert: Alert, window: DpSize? = null): AppRobot {
        val app = AppRobot(rule, AppState(listOf(Alarm(1, 6, 45, alert = alert))), window)
        rule.onNodeWithText("06:45").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        app.scrollAndClick("Sound")
        return app
    }

    @Test
    fun soundVolumeAndVibration_areSavedWithTheAlarm() {
        val app = openSoundOf(Alert())
        app.click("Argon")
        app.scrollAndClick("Neon")
        app.click(R.string.back)
        rule.onNodeWithContentDescription("Volume").performSemanticsAction(SemanticsActions.SetProgress) { it(42f) }
        app.scrollAndClick("15 s")
        app.scrollAndClick("Heartbeat")
        app.scrollAndClick("Ring in silent mode")
        app.scrollAndClick("Never")
        app.click(R.string.back)
        rule.onNodeWithText("Neon, 40%, gradual").assertExists()
        app.click(R.string.save)

        val expected = Alert(
            sound = FakePhoneSounds.sound("Neon"),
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
        app.click("Argon")
        app.scrollAndClick("Play Carbon")
        rule.onNodeWithContentDescription("Stop the sound").assertExists()
        app.click("Stop the sound")
        rule.onNodeWithContentDescription("Stop the sound").assertDoesNotExist()
        app.button("Argon").assertIsSelected()
    }

    @Test
    fun sound_stopsByItselfAndWhenLeaving() {
        val app = openSoundOf(Alert())
        app.click("Play Argon")
        rule.onNodeWithContentDescription("Stop the sound").assertExists()
        rule.mainClock.advanceTimeBy(11_000)
        rule.onNodeWithContentDescription("Stop the sound").assertDoesNotExist()

        app.click("Play Argon")
        app.click("Argon")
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
        app.click(R.string.add)
        app.click(R.string.tab_alarm)
        app.click(R.string.save)
        assertEquals(listOf(Buzz.Pulse, Buzz.Strong), app.state.alarms.sortedBy { it.id }.map { it.alert.buzz })
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_showsTheListNextToTheOptions() {
        val app = openSoundOf(Alert(), TALL)
        assertTrue(app.button("Heartbeat") isLeftOf app.button("Argon"))
        rule.onNodeWithText("From your tablet").assertIsDisplayed()

        app.scrollAndClick("Neon")
        app.scrollAndClick("Heartbeat")
        rule.onAllNodesWithContentDescription("Stop the sound")[0].assertExists()
        app.click(R.string.back)
        app.click(R.string.save)
        val alert = app.state.alarms.single().alert
        assertEquals(FakePhoneSounds.sound("Neon"), alert.sound)
        assertEquals(Buzz.Heartbeat, alert.buzz)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun smallTablet_hasNoRoomForTheListNextToTheOptions() {
        val app = openSoundOf(Alert(), DpSize(600.dp, 960.dp))
        rule.onNodeWithText("Neon").assertDoesNotExist()
        app.button("Heartbeat").assertExists()
    }
}
