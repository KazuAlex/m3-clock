// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.system.RingService
import io.gitlab.kazualex.m3clock.ui.ring.AlarmFlow
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The ringing alarm, then "Are you awake?". It opens over the lock screen, where it can be snoozed or dismissed without
 * unlocking the phone. It also shows the challenge of a snoozed alarm dismissed from the app.
 */
class AlarmActivity : AppCompatActivity() {
    /** The snoozed alarm to dismiss, if it was opened for that. */
    private var snoozedId by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        enableEdgeToEdge()
        readIntent()
        setContent {
            val state by clockApplication.repository.states.collectAsStateWithLifecycle(null)
            state?.let { state ->
                val active = state.shownAlarm ?: state.active.find { it.alarm.id == snoozedId }
                if (active == null) {
                    // Over, snoozed or given up, from here or from the notification.
                    LaunchedEffect(Unit) { finish() }
                } else {
                    if (active.isRinging) {
                        LaunchedEffect(active.ringingSince) { RingService.seenAlarm.value = active.ringingSince }
                    }
                    active.askedUntil?.let { end ->
                        // The planned wake-up does the same, but Android can delay it a little.
                        LaunchedEffect(end) {
                            delay(end - System.currentTimeMillis())
                            clockApplication.scope.launch { clockApplication.repository.tick() }
                        }
                    }
                    M3ClockTheme(state.look, state.color) {
                        key(active.alarm.id, active.ringingSince) {
                            AlarmFlow(
                                active = active,
                                onSnooze = { clockApplication.update { now, _ -> snooze(active.alarm.id, now) } },
                                onDismiss = { dismiss(active) },
                                onAwake = { confirmAwake(active) },
                                onClose = ::finish
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent()
    }

    private fun readIntent() {
        snoozedId = intent.getIntExtra(SNOOZED_ID, -1).takeIf { intent.hasExtra(SNOOZED_ID) }
    }

    private fun dismiss(active: ActiveAlarm) {
        val id = active.alarm.id
        if (active.snoozedUntil == null) {
            clockApplication.update { now, _ -> stopRinging(id, now) }
            if (active.alarm.isReminder) sayDismissed()
        } else {
            // Someone who comes here by themselves is awake.
            clockApplication.update { _, _ -> dismiss(id) }
            sayDismissed()
        }
    }

    private fun confirmAwake(active: ActiveAlarm) {
        if (!active.canAnswer(System.currentTimeMillis())) return
        clockApplication.update { now, _ -> confirmAwake(now) }
        sayDismissed()
    }

    private fun sayDismissed() {
        Toast.makeText(this, R.string.alarm_dismissed, Toast.LENGTH_SHORT).show()
    }

    private fun showOverLockScreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        private const val SNOOZED_ID = "snoozedId"

        fun intent(context: Context, snoozedId: Int? = null): Intent = Intent(context, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply { snoozedId?.let { putExtra(SNOOZED_ID, it) } }

        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
