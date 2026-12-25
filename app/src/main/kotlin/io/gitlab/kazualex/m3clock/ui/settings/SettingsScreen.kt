// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.settings

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.DEFAULT_COLOR
import io.gitlab.kazualex.m3clock.model.LANGUAGES
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.ThemeColor
import io.gitlab.kazualex.m3clock.model.appLanguage
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.GroupTitle
import io.gitlab.kazualex.m3clock.ui.components.OptionRow
import io.gitlab.kazualex.m3clock.ui.components.Segment
import io.gitlab.kazualex.m3clock.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3clock.ui.components.SwitchRow
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.icon
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.sound.AlertScreen
import io.gitlab.kazualex.m3clock.ui.sound.alertText
import io.gitlab.kazualex.m3clock.ui.sound.icon
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.theme.seed

@Composable
fun SettingsScreen(
    look: Look,
    color: ThemeColor,
    matchIcon: Boolean,
    defaultAlert: Alert,
    onChange: (StateChange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isSoundOpen by rememberSaveable { mutableStateOf(false) }
    var isAboutOpen by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val page = when {
        isSoundOpen -> SettingsPage.Sound
        isAboutOpen -> SettingsPage.About
        else -> SettingsPage.Main
    }
    AnimatedPages(page, modifier, transform = { _, to -> slideThrough(to != SettingsPage.Main) }) { shown ->
        when (shown) {
            SettingsPage.Sound -> AlertScreen(
                title = stringResource(R.string.default_sound),
                alert = defaultAlert,
                onChange = { onChange { _, _ -> copy(defaultAlert = it) } },
                onClose = { isSoundOpen = false }
            )

            SettingsPage.About -> AboutScreen(onClose = { isAboutOpen = false })

            SettingsPage.Main -> MainSettings(
                look = look,
                color = color,
                matchIcon = matchIcon,
                defaultAlert = defaultAlert,
                scroll = scroll,
                onChange = onChange,
                onOpenSound = { isSoundOpen = true },
                onOpenAbout = { isAboutOpen = true },
                onBack = onBack
            )
        }
    }
}

private enum class SettingsPage { Main, Sound, About }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainSettings(
    look: Look,
    color: ThemeColor,
    matchIcon: Boolean,
    defaultAlert: Alert,
    scroll: ScrollState,
    onChange: (StateChange) -> Unit,
    onOpenSound: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(innerPadding)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ThemePreview()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GroupTitle(stringResource(R.string.theme), Modifier.padding(horizontal = 8.dp))
                SegmentedChoice(
                    segments = Look.entries.map {
                        val icon = if (it == look) R.drawable.ic_check else it.icon
                        Segment(it, stringResource(it.nameRes), icon = icon)
                    },
                    selected = look,
                    onSelect = { onChange { _, _ -> copy(look = it) } }
                )
            }
            Column {
                GroupTitle(stringResource(R.string.main_color), Modifier.padding(horizontal = 8.dp))
                Text(
                    text = stringResource(R.string.main_color_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)
                )
                ColorPicker(color, onSelect = { onChange { _, _ -> copy(color = it) } })
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OptionRow(
                    icon = defaultAlert.icon,
                    title = stringResource(R.string.default_sound),
                    subtitle = alertText(defaultAlert),
                    shape = groupShape(0, 3),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = onOpenSound)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SwitchRow(
                    icon = R.drawable.ic_palette,
                    title = stringResource(R.string.match_icon),
                    subtitle = stringResource(R.string.match_icon_text),
                    checked = matchIcon,
                    onChange = { onChange { _, _ -> copy(matchIcon = it) } },
                    shape = groupShape(1, 3)
                )
                LanguageRow(groupShape(2, 3))
            }
            About(onOpenAbout)
        }
    }
}

@Composable
private fun ThemePreview() {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.preview), style = MaterialTheme.typography.titleMedium)
                Text(PREVIEW_TIME, style = MaterialTheme.typography.displayLarge)
            }
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary) {
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_alarm_filled), null, Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun ColorPicker(selected: ThemeColor, onSelect: (ThemeColor) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ThemeColor.entries.chunked(COLORS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { Swatch(it, it == selected, onClick = { onSelect(it) }, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(color: ThemeColor, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val outerRadius by animateDpAsState(if (isSelected) 18.dp else 28.dp)
    val innerRadius by animateDpAsState(if (isSelected) 12.dp else 21.dp)
    val ring = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .border(3.dp, ring, RoundedCornerShape(outerRadius))
                .padding(7.dp)
                .background(color.seed, RoundedCornerShape(innerRadius)),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                val tint = if (color.seed.luminance() > LIGHT_SEED) Color.Black else Color.White
                Icon(painterResource(R.drawable.ic_check), null, tint = tint)
            }
        }
        Text(
            text = stringResource(color.nameRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.run { if (isSelected) onSurface else onSurfaceVariant },
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LanguageRow(shape: Shape) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val current = LocalConfiguration.current.locales[0].appLanguage
    OptionRow(
        icon = R.drawable.ic_translate,
        title = stringResource(R.string.language),
        subtitle = LANGUAGES.getValue(current),
        shape = shape,
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer).clickable { isOpen = true }
    )
    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(stringResource(R.string.language)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    LANGUAGES.forEach { (code, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(code == current, role = Role.RadioButton) {
                                    isOpen = false
                                    // Same setting as the one in the phone's own settings.
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                                }
                                .height(56.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = code == current, onClick = null)
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun About(onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Logo(Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.about_text) + "\n" + stringResource(R.string.about_license),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The app's logo in the chosen colors, at three o'clock like on the launch screen. */
@Composable
internal fun Logo(modifier: Modifier = Modifier) {
    Box(modifier) {
        val colors = MaterialTheme.colorScheme
        Icon(painterResource(R.drawable.widget_logo_dial), null, tint = colors.primary)
        Icon(painterResource(R.drawable.widget_logo_hour), null, Modifier.rotate(90f), tint = colors.primaryContainer)
        Icon(painterResource(R.drawable.widget_logo_minute), null, tint = colors.onPrimary)
    }
}

private const val PREVIEW_TIME = "07:30"
private const val COLORS_PER_ROW = 4

/** Above this luminance, a black check mark is easier to see than a white one. */
private const val LIGHT_SEED = 0.3f

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    M3ClockTheme { SettingsScreen(Look.System, DEFAULT_COLOR, matchIcon = false, Alert(), onChange = {}, onBack = {}) }
}
