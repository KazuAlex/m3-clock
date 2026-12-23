package io.gitlab.kazualex.m3clock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.gitlab.kazualex.m3clock.ui.M3ClockApp
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Without its default fade-out, the system splash hands over to ours with no flicker.
        installSplashScreen().setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            M3ClockTheme {
                M3ClockApp()
            }
        }
    }
}
