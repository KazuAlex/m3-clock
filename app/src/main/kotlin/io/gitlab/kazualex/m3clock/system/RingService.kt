// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Runs while an alarm or a timer rings, or a timer counts down. It follows the saved state. */
class RingService : LifecycleService() {
    private val notifications by lazy { ClockNotifications(this) }
    private val ringer by lazy { Ringer(this, lifecycleScope) }
    private val wakeLock by lazy {
        getSystemService<PowerManager>()!!.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "M3Clock:ring")
    }
    private var lastStartId = 0

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        lifecycleScope.launch {
            combine(clockApplication.repository.states, seenAlarm, ::Pair).collectLatest { (state) ->
                follow(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        lastStartId = startId
        // Android wants a notification right away, before the state is read.
        val state = clockApplication.repository.latest.value ?: AppState()
        val (id, notification) = notifications.foreground(state, System.currentTimeMillis(), isAlarmSeen(state))
            ?: notifications.placeholder()
        enterForeground(id, notification)
        return START_STICKY
    }

    private suspend fun follow(state: AppState) {
        if (!isNeeded(state)) {
            isRunning = false
            ringer.stop()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            // The notification of a paused timer was removed with the service.
            notifications.show(state, System.currentTimeMillis())
            stopSelf(lastStartId)
            return
        }
        isRunning = true
        ringer.follow(state)
        if (state.isRinging) {
            if (!wakeLock.isHeld) wakeLock.acquire(WAKE_LOCK_LIMIT)
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }
        notifications.foreground(state, System.currentTimeMillis(), isAlarmSeen(state))?.let { (id, notification) ->
            enterForeground(id, notification)
        }
        notifications.show(state, System.currentTimeMillis())
        while (state.timer.phase == CountdownTimer.Phase.Running) {
            delay((state.timer.total / PROGRESS_STEPS).coerceAtLeast(MIN_PROGRESS_DELAY))
            notifications.showTimer(state, System.currentTimeMillis())
        }
    }

    private fun isAlarmSeen(state: AppState): Boolean {
        val ringingSince = state.ringingAlarm?.ringingSince ?: return false
        return ringingSince == seenAlarm.value
    }

    private fun enterForeground(id: Int, notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, id, notification, type)
        } catch (e: IllegalStateException) {
            // Refused when Android restarts the service by itself: it rings without being protected.
            Log.w(TAG, "Could not enter the foreground", e)
        }
    }

    override fun onDestroy() {
        isRunning = false
        ringer.stop()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "M3Clock"

        /** Only a safety net: an alarm can be set to ring until it is dismissed. */
        private const val WAKE_LOCK_LIMIT = 24 * 60 * 60_000L
        private const val PROGRESS_STEPS = 200
        private const val MIN_PROGRESS_DELAY = 1_000L

        @Volatile
        var isRunning = false
            private set

        /** When the alarm already shown on the whole screen started to ring. */
        val seenAlarm = MutableStateFlow<Long?>(null)

        fun isNeeded(state: AppState) = state.isRinging || state.timer.phase == CountdownTimer.Phase.Running

        fun intent(context: Context) = Intent(context, RingService::class.java)
    }
}
