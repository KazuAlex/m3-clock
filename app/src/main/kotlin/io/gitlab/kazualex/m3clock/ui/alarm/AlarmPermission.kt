// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.system.ClockNotifications
import io.gitlab.kazualex.m3clock.system.canBeExact

/** What an alarm needs to ring on time and show on the lock screen. The user can take each one away. */
enum class AlarmPermission(@param:StringRes val title: Int, @param:StringRes val text: Int) {
    ExactAlarms(R.string.exact_alarms_off_title, R.string.exact_alarms_off_text),
    Notifications(R.string.notifications_off_title, R.string.notifications_off_text),
    FullScreen(R.string.full_screen_off_title, R.string.full_screen_off_text);

    private fun isMissing(context: Context): Boolean = when (this) {
        ExactAlarms -> !context.getSystemService<AlarmManager>()!!.canBeExact()

        Notifications -> {
            val manager = NotificationManagerCompat.from(context)
            val channel = manager.getNotificationChannelCompat(ClockNotifications.RINGING_CHANNEL)
            !manager.areNotificationsEnabled() || channel?.importance == NotificationManagerCompat.IMPORTANCE_NONE
        }

        FullScreen ->
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !context.getSystemService<NotificationManager>()!!.canUseFullScreenIntent()
    }

    /** The page of the phone's settings where it can be given back. */
    @SuppressLint("InlinedApi") // Each one can only be missing on versions that have its page.
    fun settings(context: Context): Intent {
        val app = "package:${context.packageName}".toUri()
        return when (this) {
            ExactAlarms -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app)

            Notifications ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

            FullScreen -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app)
        }
    }

    companion object {
        fun firstMissing(context: Context) = entries.firstOrNull { it.isMissing(context) }
    }
}
