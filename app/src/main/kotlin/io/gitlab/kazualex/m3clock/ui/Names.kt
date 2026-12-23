package io.gitlab.kazualex.m3clock.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.MathLevel
import io.gitlab.kazualex.m3clock.model.Mood
import io.gitlab.kazualex.m3clock.model.Region
import io.gitlab.kazualex.m3clock.model.ThemeColor
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.model.Tune

@get:StringRes
val CountdownTimer.nameRes get() = preset?.nameRes ?: R.string.tab_timer

@get:StringRes
val TimerPreset.nameRes
    get() = when (this) {
        TimerPreset.Tea -> R.string.preset_tea
        TimerPreset.Pasta -> R.string.preset_pasta
        TimerPreset.Nap -> R.string.preset_nap
    }

@get:StringRes
val Region.nameRes
    get() = when (this) {
        Region.Africa -> R.string.region_africa
        Region.Americas -> R.string.region_americas
        Region.Asia -> R.string.region_asia
        Region.Europe -> R.string.region_europe
        Region.Oceania -> R.string.region_oceania
    }

@get:StringRes
val ChallengeType.nameRes
    get() = when (this) {
        ChallengeType.None -> R.string.challenge_none
        ChallengeType.Math -> R.string.challenge_math
        ChallengeType.Qr -> R.string.challenge_qr
    }

@get:StringRes
val ChallengeType.descriptionRes
    get() = when (this) {
        ChallengeType.None -> R.string.challenge_none_text
        ChallengeType.Math -> R.string.challenge_math_text
        ChallengeType.Qr -> R.string.challenge_qr_text
    }

@get:DrawableRes
val ChallengeType.icon
    get() = when (this) {
        ChallengeType.None -> R.drawable.ic_alarm
        ChallengeType.Math -> R.drawable.ic_calculate
        ChallengeType.Qr -> R.drawable.ic_qr_code
    }

@get:StringRes
val MathLevel.nameRes
    get() = when (this) {
        MathLevel.Easy -> R.string.level_easy
        MathLevel.Medium -> R.string.level_medium
        MathLevel.Hard -> R.string.level_hard
    }

@get:StringRes
val Tune.nameRes
    get() = when (this) {
        Tune.Daybreak -> R.string.tune_daybreak
        Tune.Tide -> R.string.tune_tide
        Tune.Birdsong -> R.string.tune_birdsong
        Tune.MusicBox -> R.string.tune_music_box
        Tune.Marimba -> R.string.tune_marimba
        Tune.Piano -> R.string.tune_piano
        Tune.Pulse -> R.string.tune_pulse
        Tune.LiftOff -> R.string.tune_lift_off
        Tune.OldClock -> R.string.tune_old_clock
        Tune.Digital -> R.string.tune_digital
    }

@get:StringRes
val Mood.nameRes
    get() = when (this) {
        Mood.Gentle -> R.string.mood_gentle
        Mood.Melodic -> R.string.mood_melodic
        Mood.Energetic -> R.string.mood_energetic
        Mood.Classic -> R.string.mood_classic
    }

@get:StringRes
val Buzz.nameRes
    get() = when (this) {
        Buzz.Soft -> R.string.buzz_soft
        Buzz.Pulse -> R.string.buzz_pulse
        Buzz.Heartbeat -> R.string.buzz_heartbeat
        Buzz.Strong -> R.string.buzz_strong
    }

@get:StringRes
val Look.nameRes
    get() = when (this) {
        Look.Light -> R.string.theme_light
        Look.Dark -> R.string.theme_dark
        Look.System -> R.string.theme_system
    }

@get:DrawableRes
val Look.icon
    get() = when (this) {
        Look.Light -> R.drawable.ic_light_mode
        Look.Dark -> R.drawable.ic_dark_mode
        Look.System -> R.drawable.ic_brightness_auto
    }

@get:StringRes
val ThemeColor.nameRes
    get() = when (this) {
        ThemeColor.Red -> R.string.color_red
        ThemeColor.Pink -> R.string.color_pink
        ThemeColor.Purple -> R.string.color_purple
        ThemeColor.DeepPurple -> R.string.color_deep_purple
        ThemeColor.Indigo -> R.string.color_indigo
        ThemeColor.Blue -> R.string.color_blue
        ThemeColor.Cyan -> R.string.color_cyan
        ThemeColor.Teal -> R.string.color_teal
        ThemeColor.Green -> R.string.color_green
        ThemeColor.LightGreen -> R.string.color_light_green
        ThemeColor.Amber -> R.string.color_amber
        ThemeColor.DeepOrange -> R.string.color_deep_orange
    }
