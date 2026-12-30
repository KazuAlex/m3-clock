// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.model.dayAt
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmSaver
import io.gitlab.kazualex.m3clock.ui.alarm.EditAlarmScreen
import io.gitlab.kazualex.m3clock.ui.alarm.PauseSheet
import io.gitlab.kazualex.m3clock.ui.changelog.WhatsNew
import io.gitlab.kazualex.m3clock.ui.components.AddMenu
import io.gitlab.kazualex.m3clock.ui.components.AddMenuState
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.opens
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.components.under
import io.gitlab.kazualex.m3clock.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3clock.ui.splash.SplashScreen
import io.gitlab.kazualex.m3clock.ui.stopwatch.StopwatchScreen
import io.gitlab.kazualex.m3clock.ui.tablet.Place
import io.gitlab.kazualex.m3clock.ui.tablet.TabletScreen
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.timer.NewTimer
import io.gitlab.kazualex.m3clock.ui.timer.TimerScreen
import io.gitlab.kazualex.m3clock.ui.world.AddCityScreen
import io.gitlab.kazualex.m3clock.ui.world.EditClocks
import java.time.ZoneId
import kotlinx.coroutines.launch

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
    // Here rather than in the editor, to survive a folding phone that opens or closes.
    var draft by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(Alarm()) }
    // The alarm to pause instead of turning it off.
    var pausingId by rememberSaveable { mutableStateOf<Int?>(null) }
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
    fun offer(message: String, action: String, onAct: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, action, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAct()
        }
    }
    fun offerUndo(message: String, undo: StateChange) =
        offer(message, resources.getString(R.string.undo)) { onChange(undo) }
    fun skippedText(alarm: Alarm): String {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val back = alarm.skippingNext(now, zone).nextAfter(now, zone) ?: now
        return resources.getString(R.string.next_skipped, context.dayInSentence(dayAt(back, zone), dayAt(now, zone)))
    }

    fun sayWhenRinging(alarm: Alarm) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        // As it is saved.
        val saved = alarm.withFreshPause(now, zone)
        val next = saved.nextAfter(now, zone) ?: return
        val day = context.dayInSentence(dayAt(next, zone), dayAt(now, zone))
        say(
            when {
                saved.isReminder -> resources.getString(R.string.reminder_set_for, day, saved.time)
                saved.isSkippingAt(now, zone) -> resources.getString(R.string.next_skipped, day)
                saved.isPausedAt(now, zone) -> resources.getString(R.string.paused_until, day)
                else -> resources.getString(R.string.alarm_set_for, context.span(next - now))
            }
        )
    }

    /** Undoing it leaves the alarm on, even when it was off before a pause was offered instead. */
    fun skip(alarm: Alarm) {
        onChange { now, zone -> skipAlarm(alarm.id, now, zone) }
        offerUndo(skippedText(alarm)) { now, zone -> setAlarmEnabled(alarm.id, true, now, zone) }
    }

    val askNotifications = rememberNotificationRequest()

    fun edit(alarm: Alarm) {
        // On a tablet, the list remains next to the editor: nothing is lost by tapping the same alarm again.
        val edited = (screen as? Screen.Edit)?.alarm
        if (edited?.id != alarm.id || edited.isReminder != alarm.isReminder) {
            draft = alarm
            screen = Screen.Edit(alarm)
        }
    }

    val events = HomeEvents(
        onChange = onChange,
        onNeedNotifications = askNotifications,
        onOpenSettings = { screen = Screen.Settings },
        onEdit = ::edit,
        onEnable = { alarm, isEnabled ->
            val isTooLate = isEnabled &&
                alarm.nextAfter(System.currentTimeMillis(), ZoneId.systemDefault()) == null
            if (!isTooLate) onChange { now, zone -> setAlarmEnabled(alarm.id, isEnabled, now, zone) }
            if (isTooLate) {
                // To choose another day.
                edit(alarm)
            } else if (isEnabled) {
                askNotifications()
                sayWhenRinging(alarm.withPause(null))
            } else if (alarm.canPause) {
                offer(resources.getString(R.string.alarm_off), resources.getString(R.string.pause_instead)) {
                    pausingId = alarm.id
                }
            } else {
                snackbar.currentSnackbarData?.dismiss()
            }
        },
        onSkip = ::skip,
        onAddCity = { screen = Screen.AddCity },
        onRemoveCity = { city ->
            val index = state.cities.indexOf(city.id)
            val name = city.nameIn(resources.configuration.locales[0])
            offerUndo(resources.getString(R.string.city_removed, name)) { _, _ -> restoreCity(city.id, index) }
            onChange { _, _ -> removeCity(city.id) }
        },
        onRemoveTimer = { timer ->
            val index = state.timers.indexOf(timer)
            offerUndo(resources.getString(R.string.timer_deleted)) { _, _ -> restoreTimer(timer, index) }
            onChange { _, _ -> removeTimer(timer.id) }
        }
    )
    val editor = @Composable { edited: Alarm ->
        key(edited.id, edited.isReminder) {
            EditAlarmScreen(
                draft = draft,
                onChange = { draft = it },
                onSave = { alarm ->
                    onChange { now, zone -> saveAlarm(alarm, now, zone) }
                    askNotifications()
                    sayWhenRinging(alarm)
                    screen = Screen.Home
                },
                onDelete = { alarm ->
                    onChange { _, _ -> deleteAlarm(alarm.id) }
                    say(
                        resources.getString(
                            if (alarm.isReminder) R.string.reminder_deleted else R.string.alarm_deleted
                        )
                    )
                    screen = Screen.Home
                },
                onPreview = { alarm -> onChange { now, _ -> previewAlarm(alarm, now) } },
                onClose = { screen = Screen.Home }
            )
        }
    }

    val layout = windowLayout()
    M3ClockTheme(state.look, state.color) {
        AnimatedPages(
            page = screen,
            modifier = modifier.background(MaterialTheme.colorScheme.surface),
            transform = { from, to ->
                if (from == Screen.Splash) fadeIn() togetherWith fadeOut() else slideThrough(to != Screen.Home)
            },
            // On a tablet, only the panes change.
            contentKey = { if (layout.isTablet) it == Screen.Splash else it }
        ) { shown ->
            when (shown) {
                // Always in the colors of the logo, like the system splash screen before it.
                Screen.Splash -> M3ClockTheme(state.look) { SplashScreen(onFinish = { screen = Screen.Home }) }

                else if (layout.isTablet) -> TabletScreen(
                    isWide = layout == WindowLayout.WideTablet,
                    state = state,
                    place = Place(currentTab, shown),
                    events = events,
                    onSelectTab = {
                        currentTab = it
                        screen = Screen.Home
                    },
                    onGoHome = { screen = Screen.Home },
                    editor = editor,
                    snackbarHost = { SnackbarHost(snackbar) }
                )

                Screen.Home -> HomeScreen(
                    state = state,
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    events = events,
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
                        onChoose = { city, isChosen -> onChange { _, _ -> chooseCity(city.id, isChosen) } },
                        onClose = { screen = Screen.Home }
                    )
                }

                is Screen.Edit -> editor(shown.alarm)
            }
        }
        state.alarms.find { it.id == pausingId && it.canPause }?.let { alarm ->
            PauseSheet(
                alarm = alarm,
                onPause = { until ->
                    onChange { now, zone -> pauseAlarm(alarm.id, until, now, zone) }
                    sayWhenRinging(alarm.withPause(until))
                },
                onSkip = { skip(alarm) },
                onDismiss = { pausingId = null }
            )
        }
        if (screen != Screen.Splash && (layout.isTablet || screen == Screen.Home)) {
            WhatsNew(state.seenVersion, onSee = { version -> onChange { _, _ -> copy(seenVersion = version) } })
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

/** What the home screen shows: a tab, or one of its pages. */
private enum class HomePage(@StringRes val title: Int) {
    Alarms(R.string.tab_alarm),
    World(R.string.title_world),
    EditClocks(R.string.edit_clocks),
    Timers(R.string.tab_timer),
    FirstTimer(R.string.tab_timer),
    NewTimer(R.string.new_timer),
    Stopwatch(R.string.title_stopwatch),
    Bedtime(R.string.tab_bedtime)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: AppState,
    currentTab: Tab,
    onSelectTab: (Tab) -> Unit,
    events: HomeEvents,
    snackbarHost: @Composable () -> Unit
) {
    var wantsToEditClocks by rememberSaveable { mutableStateOf(false) }
    var wantsToAddTimer by rememberSaveable { mutableStateOf(false) }
    val hasClocks = state.cities.isNotEmpty()
    val page = when (currentTab) {
        Tab.Alarm -> HomePage.Alarms

        Tab.World -> if (wantsToEditClocks && hasClocks) HomePage.EditClocks else HomePage.World

        Tab.Timer -> when {
            state.timers.isEmpty() -> HomePage.FirstTimer
            wantsToAddTimer -> HomePage.NewTimer
            else -> HomePage.Timers
        }

        Tab.Stopwatch -> HomePage.Stopwatch

        Tab.Bedtime -> HomePage.Bedtime
    }
    BackHandler(enabled = currentTab != Tab.Alarm) {
        when (page) {
            HomePage.EditClocks -> wantsToEditClocks = false
            HomePage.NewTimer -> wantsToAddTimer = false
            else -> onSelectTab(Tab.Alarm)
        }
    }

    val addMenu = remember { AddMenuState() }
    Scaffold(
        modifier = Modifier.under(addMenu),
        topBar = {
            TopAppBar(
                title = { AnimatedPages(page.title) { Text(stringResource(it)) } },
                navigationIcon = {
                    AnimatedVisibility(
                        visible = page == HomePage.NewTimer,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        IconButton(onClick = { wantsToAddTimer = false }) {
                            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    AnimatedPages(page == HomePage.EditClocks, contentAlignment = Alignment.CenterEnd) { isEditing ->
                        if (isEditing) {
                            Button(onClick = { wantsToEditClocks = false }, Modifier.padding(horizontal = 8.dp)) {
                                Text(stringResource(R.string.done))
                            }
                        } else {
                            HomeActions(
                                onEditClocks = {
                                    wantsToEditClocks = true
                                }.takeIf { page == HomePage.World && hasClocks },
                                onOpenSettings = events.onOpenSettings
                            )
                        }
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
            val description = when (page) {
                HomePage.Alarms -> R.string.add
                HomePage.World -> R.string.add_city.takeIf { hasClocks }
                HomePage.Timers -> R.string.add_timer
                else -> null
            }
            AddButton(description, modifier = Modifier.opens(addMenu), onClick = {
                when (page) {
                    HomePage.Alarms -> addMenu.isOpen = true
                    HomePage.World -> events.onAddCity()
                    HomePage.Timers -> wantsToAddTimer = true
                    else -> Unit
                }
            })
        }
    ) { innerPadding ->
        PageContent(
            page = page,
            state = state,
            events = events,
            onStartTimer = { duration, preset ->
                events.startTimer(duration, preset)
                wantsToAddTimer = false
            },
            modifier = Modifier.padding(innerPadding)
        )
    }
    AddMenu(addMenu, events.alarmChoices(state.defaultAlert), elevation = 6.dp)
}

/** The buttons at the top right. The one to edit the clocks is only there with [onEditClocks]. */
@Composable
private fun HomeActions(onEditClocks: (() -> Unit)?, onOpenSettings: () -> Unit) {
    Row {
        AnimatedVisibility(onEditClocks != null, enter = fadeIn(), exit = fadeOut()) {
            IconButton(onClick = { onEditClocks?.invoke() }) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_clocks))
            }
        }
        IconButton(onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
        }
    }
}

@Composable
private fun PageContent(
    page: HomePage,
    state: AppState,
    events: HomeEvents,
    onStartTimer: (duration: Long, preset: TimerPreset?) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedPages(page, modifier) { shown ->
        when (shown) {
            HomePage.Alarms -> Alarms(state, events)
            HomePage.World -> Clocks(state, isEditing = false, events)
            HomePage.EditClocks -> Clocks(state, isEditing = true, events)
            HomePage.Timers -> TimerScreen(state.timers, events.onChange, events.onRemoveTimer)
            HomePage.FirstTimer, HomePage.NewTimer -> NewTimer(onStartTimer)
            HomePage.Stopwatch -> StopwatchScreen(state.stopwatch, events.onChange, events.onNeedNotifications)
            HomePage.Bedtime -> Sleep(state, events)
        }
    }
}

/** Without a [description], it goes away. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddButton(@StringRes description: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var lastDescription by remember { mutableStateOf(description) }
    if (description != null) lastDescription = description
    AnimatedVisibility(
        visible = description != null,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut()
    ) {
        MediumFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(painterResource(R.drawable.ic_add), lastDescription?.let { stringResource(it) }, Modifier.size(28.dp))
        }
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
                    Crossfade(selected) {
                        Icon(painterResource(if (it) tab.selectedIcon else tab.icon), contentDescription = null)
                    }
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
            currentTab = Tab.Alarm,
            onSelectTab = {},
            events = HomeEvents({}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {}),
            snackbarHost = {}
        )
    }
}
