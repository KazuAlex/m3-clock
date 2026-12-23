package io.gitlab.kazualex.m3clock.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.gitlab.kazualex.m3clock.AlarmActivity
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmPermission
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmScreen
import io.gitlab.kazualex.m3clock.ui.alarm.EditAlarmScreen
import io.gitlab.kazualex.m3clock.ui.bedtime.BedtimeScreen
import io.gitlab.kazualex.m3clock.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3clock.ui.splash.SplashScreen
import io.gitlab.kazualex.m3clock.ui.stopwatch.StopwatchScreen
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.timer.TimerScreen
import io.gitlab.kazualex.m3clock.ui.world.CitiesSheet
import io.gitlab.kazualex.m3clock.ui.world.WorldScreen
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private sealed interface Screen {
    @Serializable
    data object Splash : Screen

    @Serializable
    data object Home : Screen

    @Serializable
    data object Settings : Screen

    @Serializable
    data class Edit(val alarm: Alarm) : Screen
}

private val ScreenSaver =
    Saver<Screen, String>({ Json.encodeToString(it) }, { Json.decodeFromString<Screen>(it) })

@Composable
fun M3ClockApp(
    state: AppState,
    onChange: (StateChange) -> Unit,
    modifier: Modifier = Modifier,
    requestedTab: Tab? = null,
    onRequestedTabShow: () -> Unit = {}
) {
    // Saved, so the splash screen does not come back on rotation.
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf(Screen.Splash) }
    var currentTab by rememberSaveable { mutableStateOf(Tab.Alarm) }
    val currentOnRequestedTabShow by rememberUpdatedState(onRequestedTabShow)
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            screen = Screen.Home
            currentOnRequestedTabShow()
        }
    }

    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun say(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    fun sayWhenRinging(alarm: Alarm) {
        val now = System.currentTimeMillis()
        val left = context.span(alarm.nextAfter(now, ZoneId.systemDefault()) - now)
        say(resources.getString(R.string.alarm_set_for, left))
    }

    val askNotifications = rememberNotificationRequest()

    Crossfade(targetState = screen, modifier = modifier, label = "screen") { shown ->
        if (shown == Screen.Splash) {
            // Always in the colors of the logo, like the system splash screen before it.
            M3ClockTheme(state.look) { SplashScreen(onFinish = { screen = Screen.Home }) }
            return@Crossfade
        }
        M3ClockTheme(state.look, state.color) {
            when (shown) {
                Screen.Splash -> Unit

                Screen.Home -> HomeScreen(
                    state = state,
                    onChange = onChange,
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    onNeedNotifications = askNotifications,
                    onOpenSettings = { screen = Screen.Settings },
                    onEdit = { screen = Screen.Edit(it) },
                    onEnable = { alarm, isEnabled ->
                        onChange { now, zone -> setAlarmEnabled(alarm.id, isEnabled, now, zone) }
                        if (isEnabled) {
                            askNotifications()
                            sayWhenRinging(alarm)
                        } else {
                            snackbar.currentSnackbarData?.dismiss()
                        }
                    },
                    snackbarHost = { SnackbarHost(snackbar) }
                )

                Screen.Settings -> {
                    BackHandler { screen = Screen.Home }
                    SettingsScreen(state.look, state.color, state.matchIcon, onChange, onBack = {
                        screen = Screen.Home
                    })
                }

                is Screen.Edit -> EditAlarmScreen(
                    alarm = shown.alarm,
                    onSave = { alarm ->
                        onChange { now, zone -> saveAlarm(alarm, now, zone) }
                        askNotifications()
                        sayWhenRinging(alarm)
                        screen = Screen.Home
                    },
                    onDelete = { alarm ->
                        onChange { _, _ -> deleteAlarm(alarm.id) }
                        say(resources.getString(R.string.alarm_deleted))
                        screen = Screen.Home
                    },
                    onPreview = { alarm -> onChange { now, _ -> previewAlarm(alarm, now) } },
                    onClose = { screen = Screen.Home }
                )
            }
        }
    }
}

/** Asks for the permission to show notifications, if it is missing. Android ignores it after two refusals. */
@Composable
private fun rememberNotificationRequest(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(RequestPermission()) {}
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationManagerCompat.from(context).areNotificationsEnabled()
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    currentTab: Tab,
    onSelectTab: (Tab) -> Unit,
    onNeedNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    var isChoosingCities by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = currentTab != Tab.Alarm) { onSelectTab(Tab.Alarm) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(currentTab.title)) },
                actions = {
                    IconButton(onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                    }
                }
            )
        },
        bottomBar = { TabBar(currentTab, onSelectTab) },
        snackbarHost = snackbarHost,
        floatingActionButton = {
            when (currentTab) {
                Tab.Alarm -> AddButton(stringResource(R.string.add_alarm), onClick = { onEdit(Alarm()) })
                Tab.World -> AddButton(stringResource(R.string.choose_cities), onClick = { isChoosingCities = true })
                else -> Unit
            }
        }
    ) { innerPadding ->
        TabContent(currentTab, state, onChange, onNeedNotifications, onEdit, onEnable, Modifier.padding(innerPadding))
    }
    if (isChoosingCities) CitiesSheet(state.cities, onChange, onDismiss = { isChoosingCities = false })
}

@Composable
private fun TabContent(
    tab: Tab,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Read again when coming back from the phone's settings.
    var missingPermission by remember { mutableStateOf(AlarmPermission.firstMissing(context)) }
    var canSetDoNotDisturb by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        missingPermission = AlarmPermission.firstMissing(context)
        canSetDoNotDisturb = context.getSystemService<NotificationManager>()!!.isNotificationPolicyAccessGranted
        onPauseOrDispose {}
    }

    when (tab) {
        Tab.Alarm -> AlarmScreen(
            state = state,
            missingPermission = missingPermission,
            onFixPermission = { context.startActivity(it.settings(context)) },
            onEdit = onEdit,
            onEnable = onEnable,
            onDismissSnooze = { active ->
                if (active.alarm.challenge.type == ChallengeType.None) {
                    onChange { _, _ -> dismiss(active.alarm.id) }
                } else {
                    context.startActivity(AlarmActivity.intent(context, active.alarm.id))
                }
            },
            modifier = modifier
        )

        Tab.World -> WorldScreen(state, modifier)

        Tab.Timer -> TimerScreen(state.timer, onChange, onNeedNotifications, modifier)

        Tab.Stopwatch -> StopwatchScreen(state.stopwatch, onChange, onNeedNotifications, modifier)

        Tab.Bedtime -> BedtimeScreen(
            bedtime = state.bedtime,
            canSetDoNotDisturb = canSetDoNotDisturb,
            onChange = onChange,
            onNeedNotifications = onNeedNotifications,
            onNeedDoNotDisturb = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddButton(description: String, onClick: () -> Unit) {
    MediumFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Icon(painterResource(R.drawable.ic_add), description, Modifier.size(28.dp))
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
private fun HomePreview() {
    M3ClockTheme {
        HomeScreen(
            state = AppState(),
            onChange = {},
            currentTab = Tab.Alarm,
            onSelectTab = {},
            onNeedNotifications = {},
            onOpenSettings = {},
            onEdit = {},
            onEnable = { _, _ -> },
            snackbarHost = {}
        )
    }
}
