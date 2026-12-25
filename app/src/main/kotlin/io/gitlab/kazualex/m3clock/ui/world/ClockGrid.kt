// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.ColumnsUpTo
import io.gitlab.kazualex.m3clock.ui.components.Logo
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import java.time.Instant
import java.time.ZoneId

/** The world clock of a tablet: like [WorldScreen], with a real dial and larger cities. */
@Composable
internal fun ClockGrid(cities: List<City>, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val now = currentMillis()
    Column(modifier.fillMaxSize()) {
        LargeLocalTime(now, Modifier.padding(horizontal = 24.dp))
        AnimatedPages(cities, Modifier.weight(1f), contentKey = { it.isEmpty() }) { shown ->
            if (shown.isEmpty()) {
                NoClocks(onAdd, Modifier.fillMaxSize())
                return@AnimatedPages
            }
            LazyVerticalGrid(
                columns = ColumnsUpTo(2, minWidth = 200.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(shown, key = { it.id }) { CityCard(it, now, Modifier.animateItem()) }
            }
        }
    }
}

@Composable
private fun LargeLocalTime(now: Long, modifier: Modifier = Modifier) {
    Surface(modifier, RoundedCornerShape(28.dp), MaterialTheme.colorScheme.primaryContainer) {
        BoxWithConstraints {
            val hasDial = maxWidth >= 500.dp
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LocalTimeTexts(now, timeSize = if (hasDial) 104.sp else 80.sp, Modifier.weight(1f))
                if (hasDial) {
                    val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
                    Logo(Modifier.size(152.dp), hours = time.hour + time.minute / 60f, minutes = time.minute)
                }
            }
        }
    }
}

@Composable
private fun CityCard(city: City, now: Long, modifier: Modifier = Modifier) {
    Surface(modifier, RoundedCornerShape(28.dp), MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                DayOrNight(city, now)
                CityOffset(city, now, Modifier.weight(1f))
            }
            Text(clockTime(now, city.zone), style = MaterialTheme.typography.displayMedium, maxLines = 1)
        }
    }
}

@Preview(device = "spec:width=700dp,height=800dp")
@Composable
private fun ClockGridPreview() {
    M3ClockTheme { Surface { ClockGrid(previewCities, onAdd = {}) } }
}
