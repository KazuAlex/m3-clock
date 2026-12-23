// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.service.dreams.DreamService
import android.text.format.DateFormat
import android.view.View
import android.widget.TextClock
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.theme.darkScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Android's screen saver while the phone charges. A touch leaves it. */
class NightClockService : DreamService() {
    private var scope = CoroutineScope(Dispatchers.Main)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(R.layout.night_clock)
        findViewById<TextClock>(R.id.date).apply {
            val format = DateFormat.getBestDateTimePattern(resources.configuration.locales[0], "EEEEdMMMM")
            format12Hour = format
            format24Hour = format
        }
        scope = CoroutineScope(Dispatchers.Main)
        scope.launch { clockApplication.repository.states.collect(::show) }
        scope.launch { drift() }
    }

    private fun show(state: AppState) {
        val color = state.color.darkScheme.primary.toArgb()
        findViewById<TextClock>(R.id.hours).setTextColor(color)
        findViewById<TextClock>(R.id.minutes).setTextColor(color)
        val context = ContextCompat.getContextForLanguage(this)
        val next = state.nextAlarm
        findViewById<TextView>(R.id.next_alarm).text =
            next?.let { "${clockTime(it.first)}, ${context.nameOf(it.second)}" } ?: context.getString(R.string.no_alarm)
    }

    /** Moves a little every minute, so that the digits do not mark the screen. */
    private suspend fun drift() {
        val content = findViewById<View>(R.id.content)
        val distance = resources.displayMetrics.density * DRIFT_DP
        while (true) {
            for ((x, y) in listOf(0 to 0, 1 to 1, -1 to 1, -1 to -1, 1 to -1)) {
                content.animate().translationX(x * distance).translationY(y * distance).setDuration(DRIFT_MILLIS)
                delay(MINUTE)
            }
        }
    }

    override fun onDetachedFromWindow() {
        scope.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val DRIFT_DP = 8
        const val DRIFT_MILLIS = 2_000L
        const val MINUTE = 60_000L
    }
}
