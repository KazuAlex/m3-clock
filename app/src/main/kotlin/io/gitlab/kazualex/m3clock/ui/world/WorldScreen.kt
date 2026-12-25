// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.world

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.Region
import io.gitlab.kazualex.m3clock.ui.capitalized
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.IconAndText
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.isDaytimeAt
import io.gitlab.kazualex.m3clock.ui.offsetAndDayText
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WorldScreen(cities: List<City>, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val now = currentMillis()
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LocalTime(now)
        AnimatedPages(cities, Modifier.weight(1f), contentKey = { it.isEmpty() }) { cities ->
            if (cities.isEmpty()) {
                NoClocks(onAdd, Modifier.fillMaxSize())
                return@AnimatedPages
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(cities, key = { _, city -> city.id }) { index, city ->
                    CityRow(city, now, groupShape(index, cities.size), Modifier.animateItem())
                }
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
    val isDay = city.isDaytimeAt(now)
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
            CityText(
                name = city.nameIn(LocalConfiguration.current.locales[0]),
                detail = LocalContext.current.offsetAndDayText(city.zone, now),
                modifier = Modifier.weight(1f)
            )
            Text(clockTime(now, city.zone), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** Two lines, however long the names are. */
@Composable
internal fun CityText(name: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NoClocks(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_add_world), null, Modifier.size(40.dp))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.no_clocks),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.no_clocks_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        BigButton(onAdd, height = 56.dp) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAndText(
                    icon = R.drawable.ic_add,
                    text = stringResource(R.string.add_city),
                    style = MaterialTheme.typography.titleMedium,
                    iconSize = 24.dp
                )
            }
        }
    }
}

internal val previewCities = listOf(
    City(mapOf("en" to "Montreal"), "CA", Region.Americas, "America/Toronto"),
    City(mapOf("en" to "Dakar"), "SN", Region.Africa, "Africa/Dakar"),
    City(mapOf("en" to "Tokyo"), "JP", Region.Asia, "Asia/Tokyo")
)

@PreviewLightDark
@Composable
private fun WorldPreview() {
    M3ClockTheme { Surface { WorldScreen(previewCities, onAdd = {}) } }
}

@PreviewLightDark
@Composable
private fun NoClocksPreview() {
    M3ClockTheme { Surface { WorldScreen(emptyList(), onAdd = {}) } }
}
