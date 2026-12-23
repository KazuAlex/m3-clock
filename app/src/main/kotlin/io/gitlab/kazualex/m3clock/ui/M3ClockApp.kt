package io.gitlab.kazualex.m3clock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.gitlab.kazualex.m3clock.ui.splash.SplashScreen
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

@Composable
fun M3ClockApp() {
    // Saved, so the splash screen does not come back on rotation.
    var showSplash by rememberSaveable { mutableStateOf(true) }

    Crossfade(targetState = showSplash, label = "splash") { splash ->
        if (splash) {
            SplashScreen(onFinish = { showSplash = false })
        } else {
            HomeScreen()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen() {
    var currentTab by rememberSaveable { mutableStateOf(Tab.Alarm) }

    BackHandler(enabled = currentTab != Tab.Alarm) { currentTab = Tab.Alarm }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(currentTab.title)) }) },
        bottomBar = { TabBar(currentTab = currentTab, onSelect = { currentTab = it }) }
    ) { innerPadding ->
        TabPlaceholder(tab = currentTab, modifier = Modifier.padding(innerPadding))
    }
}

@Composable
private fun TabBar(currentTab: Tab, onSelect: (Tab) -> Unit) {
    ShortNavigationBar {
        Tab.entries.forEach { tab ->
            val selected = tab == currentTab
            ShortNavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        painter = painterResource(if (selected) tab.selectedIcon else tab.icon),
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(tab.label), maxLines = 1) },
                colors = ShortNavigationBarItemDefaults.colors(
                    selectedTextColorTopIconPosition = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun HomeScreenPreview() {
    M3ClockTheme { HomeScreen() }
}
