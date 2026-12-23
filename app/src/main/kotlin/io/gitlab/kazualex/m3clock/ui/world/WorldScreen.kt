package io.gitlab.kazualex.m3clock.ui.world

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.ui.capitalized
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.MainButton
import io.gitlab.kazualex.m3clock.ui.components.Sheet
import io.gitlab.kazualex.m3clock.ui.components.TitleAndSubtitle
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.hourAt
import io.gitlab.kazualex.m3clock.ui.isDaytime
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun WorldScreen(state: AppState, modifier: Modifier = Modifier) {
    val now = currentMillis()
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LocalTime(now)
        val cities = state.cities.sorted()
        LazyColumn(
            contentPadding = PaddingValues(top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(cities, key = { _, city -> city }) { index, city ->
                CityRow(city, now, groupShape(index, cities.size), Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun LocalTime(now: Long) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
            Text(stringResource(R.string.local_time), style = MaterialTheme.typography.titleMedium)
            Text(
                text = clockTime(now),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 88.sp),
                maxLines = 1
            )
            Text(longDate(now, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun longDate(now: Long, locale: Locale): String {
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    return format.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())).capitalized(locale)
}

@Composable
private fun CityRow(city: City, now: Long, shape: Shape, modifier: Modifier = Modifier) {
    val isDay = isDaytime(city.hourAt(now))
    Surface(modifier, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .heightIn(min = 76.dp)
                .padding(start = 16.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.run { if (isDay) secondaryContainer else tertiary }
            ) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (isDay) R.drawable.ic_light_mode else R.drawable.ic_bedtime_filled), null)
                }
            }
            TitleAndSubtitle(
                title = stringResource(city.nameRes),
                subtitle = LocalContext.current.offsetText(ZoneId.of(city.zone), ZoneId.systemDefault(), now),
                modifier = Modifier.weight(1f)
            )
            Text(clockTime(now, ZoneId.of(city.zone)), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** "+13 h, tomorrow": how far [zone] is ahead of or behind [local]. */
internal fun Context.offsetText(zone: ZoneId, local: ZoneId, now: Long): String {
    val there = Instant.ofEpochMilli(now).atZone(zone)
    val here = Instant.ofEpochMilli(now).atZone(local)
    val minutes = (there.offset.totalSeconds - here.offset.totalSeconds) / 60
    val hours = abs(minutes) / 60
    val gap = if (minutes % 60 == 0) {
        getString(R.string.offset_hours, hours)
    } else {
        getString(R.string.duration_hours, hours, abs(minutes) % 60)
    }
    val offset = when {
        minutes > 0 -> getString(R.string.hours_ahead, gap)
        minutes < 0 -> getString(R.string.hours_behind, gap)
        else -> getString(R.string.same_time)
    }
    return when {
        there.toLocalDate() > here.toLocalDate() -> getString(R.string.offset_tomorrow, offset)
        there.toLocalDate() < here.toLocalDate() -> getString(R.string.offset_yesterday, offset)
        else -> offset
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CitiesSheet(
    cities: Set<City>,
    onChange: (StateChange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Sheet(stringResource(R.string.cities), onDismiss, modifier) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            City.entries.forEach { city ->
                val isSelected = city in cities
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onChange { _, _ ->
                            copy(cities = if (city in this.cities) this.cities - city else this.cities + city)
                        }
                    },
                    label = { Text(stringResource(city.nameRes)) },
                    leadingIcon = if (isSelected) {
                        { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }
                    } else {
                        null
                    }
                )
            }
        }
        MainButton(
            text = stringResource(R.string.done),
            onClick = onDismiss,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)
        )
    }
}

@PreviewLightDark
@Composable
private fun WorldPreview() {
    M3ClockTheme { Surface { WorldScreen(AppState()) } }
}
