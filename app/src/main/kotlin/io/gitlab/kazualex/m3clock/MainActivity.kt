package io.gitlab.kazualex.m3clock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.system.SoundFiles
import io.gitlab.kazualex.m3clock.system.setLauncherIcon
import io.gitlab.kazualex.m3clock.ui.M3ClockApp
import io.gitlab.kazualex.m3clock.ui.Tab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    /** Asked by a notification or a widget. */
    private var requestedTab by mutableStateOf<Tab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val repository = clockApplication.repository
        installSplashScreen().apply {
            setKeepOnScreenCondition { repository.latest.value == null }
            // Without its default fade-out, the system splash hands over to ours with no flicker.
            setOnExitAnimationListener { it.remove() }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            readIntent()
            clockApplication.scope.launch(Dispatchers.IO) {
                SoundFiles(clockApplication).clean(repository.states.first(), System.currentTimeMillis())
            }
        }
        showRingingAlarm()
        applyLookToSplash()
        setContent {
            val state by repository.latest.collectAsStateWithLifecycle()
            state?.let {
                M3ClockApp(
                    state = it,
                    onChange = clockApplication::update,
                    requestedTab = requestedTab,
                    onRequestedTabShow = { requestedTab = null }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Catches up with what changed outside: permissions, language, or a delayed alarm.
        clockApplication.scope.launch { clockApplication.repository.tick() }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        clockApplication.scope.launch {
            val state = clockApplication.repository.states.first()
            // Not while the alarm covers this screen: nothing must disturb it.
            if (!state.isRinging) setLauncherIcon(clockApplication, state.iconColor)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent()
    }

    private fun readIntent() {
        requestedTab = Tab.entries.find { it.name == intent.getStringExtra(TAB) }
    }

    /** The notification does not open by itself over an app in use, so this one does it. */
    private fun showRingingAlarm() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                clockApplication.repository.states
                    .map { it.ringingAlarm?.alarm?.id }
                    .distinctUntilChanged()
                    .collect { if (it != null) startActivity(AlarmActivity.intent(this@MainActivity)) }
            }
        }
    }

    /**
     * So that the launch screen of the system also follows the theme chosen in the app. Not with
     * UiModeManager.setApplicationNightMode(), which makes Android forget the app's language at restart.
     */
    private fun applyLookToSplash() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        lifecycleScope.launch {
            clockApplication.repository.states.map { it.look }.distinctUntilChanged().collect { look ->
                splashScreen.setSplashScreenTheme(
                    when (look) {
                        Look.Light -> R.style.Theme_M3Clock_Splash_Light
                        Look.Dark -> R.style.Theme_M3Clock_Splash_Dark
                        Look.System -> Resources.ID_NULL
                    }
                )
            }
        }
    }

    companion object {
        private const val TAB = "tab"

        fun pendingIntent(context: Context, tab: Tab): PendingIntent = PendingIntent.getActivity(
            context,
            tab.ordinal,
            Intent(context, MainActivity::class.java)
                .putExtra(TAB, tab.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
