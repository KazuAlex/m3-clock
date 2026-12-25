// SPDX-License-Identifier: AGPL-3.0-or-later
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
import androidx.compose.material3.Button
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmPermission
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmScreen
import io.gitlab.kazualex.m3clock.ui.alarm.EditAlarmScreen
import io.gitlab.kazualex.m3clock.ui.bedtime.BedtimeScreen
import io.gitlab.kazualex.m3clock.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3clock.ui.splash.SplashScreen
import io.gitlab.kazualex.m3clock.ui.stopwatch.StopwatchScreen
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.timer.NewTimer
import io.gitlab.kazualex.m3clock.ui.timer.TimerScreen
import io.gitlab.kazualex.m3clock.ui.world.AddCityScreen
import io.gitlab.kazualex.m3clock.ui.world.EditClocks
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
    data object AddCity : Screen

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
    fun offerUndo(message: String, undo: StateChange) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = resources.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onChange(undo)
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
                    onAddCity = { screen = Screen.AddCity },
                    onRemoveCity = { city ->
                        val index = state.cities.indexOf(city.id)
                        val name = city.nameIn(resources.configuration.locales[0])
                        offerUndo(resources.getString(R.string.city_removed, name)) { _, _ ->
                            restoreCity(city.id, index)
                        }
                        onChange { _, _ -> removeCity(city.id) }
                    },
                    onRemoveTimer = { timer ->
                        val index = state.timers.indexOf(timer)
                        offerUndo(resources.getString(R.string.timer_deleted)) { _, _ -> restoreTimer(timer, index) }
                        onChange { _, _ -> removeTimer(timer.id) }
                    },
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

                Screen.Settings -> SettingsScreen(
                    look = state.look,
                    color = state.color,
                    matchIcon = state.matchIcon,
                    defaultAlert = state.defaultAlert,
                    onChange = onChange,
                    onBack = { screen = Screen.Home }
                )

                Screen.AddCity -> {
                    BackHandler { screen = Screen.Home }
                    AddCityScreen(
                        chosen = state.cities,
                        onChoose = { city, isChosen ->
                            onChange { _, _ -> if (isChosen) addCity(city.id) else removeCity(city.id) }
                        },
                        onClose = { screen = Screen.Home }
                    )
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
    onAddCity: () -> Unit,
    onRemoveCity: (City) -> Unit,
    onRemoveTimer: (CountdownTimer) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    var wantsToEditClocks by rememberSaveable { mutableStateOf(false) }
    val hasClocks = currentTab == Tab.World && state.cities.isNotEmpty()
    val isEditingClocks = wantsToEditClocks && hasClocks
    var wantsToAddTimer by rememberSaveable { mutableStateOf(false) }
    val hasTimers = currentTab == Tab.Timer && state.timers.isNotEmpty()
    val isAddingTimer = wantsToAddTimer && hasTimers
    BackHandler(enabled = currentTab != Tab.Alarm) {
        when {
            isEditingClocks -> wantsToEditClocks = false
            isAddingTimer -> wantsToAddTimer = false
            else -> onSelectTab(Tab.Alarm)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        isEditingClocks -> R.string.edit_clocks
                        isAddingTimer -> R.string.new_timer
                        else -> currentTab.title
                    }
                    Text(stringResource(title))
                },
                navigationIcon = {
                    if (isAddingTimer) {
                        IconButton(onClick = { wantsToAddTimer = false }) {
                            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (isEditingClocks) {
                        Button(onClick = { wantsToEditClocks = false }, Modifier.padding(horizontal = 8.dp)) {
                            Text(stringResource(R.string.done))
                        }
                        return@TopAppBar
                    }
                    if (hasClocks) {
                        IconButton(onClick = { wantsToEditClocks = true }) {
                            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_clocks))
                        }
                    }
                    IconButton(onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                    }
                }
            )
        },
        bottomBar = {
            TabBar(currentTab, onSelect = {
                wantsToEditClocks = false
                wantsToAddTimer = false
                onSelectTab(it)
            })
        },
        snackbarHost = snackbarHost,
        floatingActionButton = {
            when {
                currentTab == Tab.Alarm ->
                    AddButton(stringResource(R.string.add_alarm), onClick = {
                        onEdit(Alarm(alert = state.defaultAlert))
                    })

                hasClocks && !isEditingClocks -> AddButton(stringResource(R.string.add_city), onAddCity)

                hasTimers && !isAddingTimer ->
                    AddButton(stringResource(R.string.add_timer), onClick = { wantsToAddTimer = true })
            }
        }
    ) { innerPadding ->
        TabContent(
            tab = currentTab,
            state = state,
            onChange = onChange,
            onNeedNotifications = onNeedNotifications,
            onEdit = onEdit,
            onEnable = onEnable,
            modifier = Modifier.padding(innerPadding),
            timers = { modifier ->
                if (hasTimers && !isAddingTimer) {
                    TimerScreen(state.timers, onChange, onRemoveTimer, modifier)
                } else {
                    NewTimer(
                        onStart = { duration, preset ->
                            onNeedNotifications()
                            onChange { now, _ -> startTimer(now, duration, preset) }
                            wantsToAddTimer = false
                        },
                        modifier = modifier
                    )
                }
            },
            worldClock = { modifier ->
                val catalog = LocalContext.current.clockApplication.cityCatalog
                val cities = remember(state.cities, catalog) { catalog.withIds(state.cities) }
                if (isEditingClocks) {
                    EditClocks(
                        cities = cities,
                        onReorder = { order -> onChange { _, _ -> copy(cities = order.map { it.id }) } },
                        onRemove = onRemoveCity,
                        modifier = modifier
                    )
                } else {
                    WorldScreen(cities, onAddCity, modifier)
                }
            }
        )
    }
}

@Composable
private fun TabContent(
    tab: Tab,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onNeedNotifications: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    timers: @Composable (modifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
    worldClock: @Composable (modifier: Modifier) -> Unit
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

        Tab.World -> worldClock(modifier)

        Tab.Timer -> timers(modifier)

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
            onAddCity = {},
            onRemoveCity = {},
            onRemoveTimer = {},
            onEnable = { _, _ -> },
            snackbarHost = {}
        )
    }
}
