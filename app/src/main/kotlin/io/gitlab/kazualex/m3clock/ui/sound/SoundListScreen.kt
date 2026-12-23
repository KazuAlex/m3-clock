package io.gitlab.kazualex.m3clock.ui.sound

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.Mood
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.model.Tune
import io.gitlab.kazualex.m3clock.system.SoundFiles
import io.gitlab.kazualex.m3clock.ui.components.GroupTitle
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sounds of the app, a file of the user, or none. */
@Composable
internal fun SoundListScreen(
    alert: Alert,
    onChange: (Alert) -> Unit,
    preview: SoundPreview,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentAlert by rememberUpdatedState(alert)
    val unreadableFile = stringResource(R.string.unreadable_file)

    // At full volume right away: this is to choose a sound, not to try the alarm.
    fun listen(sound: Sound) = preview.play(alert.copy(sound = sound, isGradual = false))

    val filePicker = rememberLauncherForActivityResult(GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = withContext(Dispatchers.IO) { SoundFiles(context).import(uri) }
            if (file == null) {
                Toast.makeText(context, unreadableFile, Toast.LENGTH_LONG).show()
            } else {
                onChange(currentAlert.copy(sound = file))
                listen(file)
            }
        }
    }

    SoundPage(stringResource(R.string.choose_sound), onClose, modifier) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val file = alert.sound as? Sound.File
            SoundRow(
                name = file?.name ?: stringResource(R.string.choose_file),
                subtitle = stringResource(R.string.choose_file_text),
                isSelected = file != null,
                onClick = {
                    preview.stop()
                    filePicker.launch("audio/*")
                },
                shape = groupShape(0, 2)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
            SoundRow(
                name = stringResource(R.string.no_sound),
                subtitle = stringResource(R.string.vibration_only),
                isSelected = alert.sound == null,
                onClick = {
                    preview.stop()
                    onChange(alert.copy(sound = null))
                },
                shape = groupShape(1, 2)
            )
            Mood.entries.forEach { mood ->
                GroupTitle(
                    text = stringResource(mood.nameRes),
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
                        .semantics { heading() }
                )
                val tunes = Tune.entries.filter { it.mood == mood }
                tunes.forEachIndexed { index, tune ->
                    val sound = Sound.BuiltIn(tune)
                    val isPlaying = preview.playing == sound
                    SoundRow(
                        name = stringResource(tune.nameRes),
                        isSelected = alert.sound == sound,
                        onClick = {
                            onChange(alert.copy(sound = sound))
                            listen(sound)
                        },
                        shape = groupShape(index, tunes.size)
                    ) {
                        PlayButton(
                            isPlaying = isPlaying,
                            name = stringResource(tune.nameRes),
                            onClick = { if (isPlaying) preview.stop() else listen(sound) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundRow(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    subtitle: String? = null,
    end: @Composable () -> Unit = {}
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.run { if (isSelected) secondaryContainer else surfaceContainer },
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
                    .heightIn(min = if (subtitle == null) 56.dp else 64.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(isSelected, onClick = null)
                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            end()
        }
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, name: String, onClick: () -> Unit) {
    val radius by animateDpAsState(if (isPlaying) 12.dp else 20.dp)
    IconButton(
        onClick = onClick,
        shape = RoundedCornerShape(radius),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isPlaying) MaterialTheme.colorScheme.primary else Color.Transparent,
            contentColor = MaterialTheme.colorScheme.run { if (isPlaying) onPrimary else onSurfaceVariant }
        )
    ) {
        Icon(
            painter = painterResource(if (isPlaying) R.drawable.ic_stop else R.drawable.ic_play),
            contentDescription = playDescription(isPlaying, name)
        )
    }
}

@PreviewLightDark
@Composable
private fun SoundListPreview() {
    M3ClockTheme { SoundListScreen(Alert(), onChange = {}, preview = rememberSoundPreview(), onClose = {}) }
}
