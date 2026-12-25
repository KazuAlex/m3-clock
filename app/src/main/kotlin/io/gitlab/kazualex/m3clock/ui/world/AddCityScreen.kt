// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.world

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.Region
import io.gitlab.kazualex.m3clock.model.parseOffset
import io.gitlab.kazualex.m3clock.model.searchable
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.components.BackButton
import io.gitlab.kazualex.m3clock.ui.components.BigButton
import io.gitlab.kazualex.m3clock.ui.components.currentMillis
import io.gitlab.kazualex.m3clock.ui.formatUtcOffset
import io.gitlab.kazualex.m3clock.ui.nameRes
import io.gitlab.kazualex.m3clock.ui.offsetText
import io.gitlab.kazualex.m3clock.ui.windowLayout
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Every city to choose from. The [chosen] ones are the ids of those already in the world clock.
 * There is no [onClose] in the pane of a wide tablet, which is always there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCityScreen(
    chosen: List<String>,
    onChoose: (City, isChosen: Boolean) -> Unit,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    val topSpace = if (windowLayout().isTablet) 16.dp else 8.dp
    val query = rememberTextFieldState()
    var region by rememberSaveable { mutableStateOf<Region?>(null) }
    val found by foundCities(query.text.toString(), region, chosen)

    Scaffold(
        modifier = modifier,
        topBar = {
            Column(Modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets).padding(top = topSpace)) {
                SearchField(query, onClose, Modifier.padding(horizontal = 16.dp).focusRequester(focusRequester))
                RegionChoice(region, onChange = { region = it }, modifier = Modifier.padding(top = 8.dp))
            }
        },
        bottomBar = {
            if (onClose == null) Spacer(Modifier.imePadding()) else ClockCount(chosen.size, onClose)
        }
    ) { innerPadding ->
        found?.let { CityList(it, chosen, onChoose, Modifier.padding(innerPadding)) }
    }
}

/**
 * Keeps the search along with its results, which come a little later.
 * The first [chosenCount] cities were already in the world clock.
 */
private class Search(val query: String, val region: Region?, val cities: List<City>, val chosenCount: Int)

/**
 * Null until the first results. The [chosen] cities come first, as they were when the search changed:
 * a city must not move away when it is tapped.
 */
@Composable
private fun foundCities(query: String, region: Region?, chosen: List<String>): State<Search?> {
    val application = LocalContext.current.clockApplication
    val locale = LocalConfiguration.current.locales[0]
    return produceState<Search?>(null, query, region, locale) {
        value = withContext(Dispatchers.Default) {
            val catalog = application.cityCatalog
            val found = catalog.find(query, region, locale, System.currentTimeMillis())
            val (first, others) = found.partition { it.id in chosen }
            Search(query, region, first.sortedBy { chosen.indexOf(it.id) } + others, first.size)
        }
    }
}

@Composable
private fun SearchField(query: TextFieldState, onClose: (() -> Unit)?, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    TextField(
        state = query,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_cities), maxLines = 1) },
        leadingIcon = {
            if (onClose == null) Icon(painterResource(R.drawable.ic_search), null) else BackButton(onClose)
        },
        trailingIcon = if (query.text.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { query.clearText() }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                }
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        onKeyboardAction = { focusManager.clearFocus() },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun RegionChoice(region: Region?, onChange: (Region?) -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.region)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (listOf(null) + Region.entries).forEach { choice ->
            FilterChip(
                selected = choice == region,
                onClick = { onChange(choice) },
                label = { Text(stringResource(choice?.nameRes ?: R.string.region_all)) }
            )
        }
    }
}

@Composable
private fun CityList(
    search: Search,
    chosen: List<String>,
    onChoose: (City, isChosen: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val now = currentMillis()
    val locale = LocalConfiguration.current.locales[0]
    val cities = search.cities
    // A new search starts from the top.
    val list = rememberSaveable(search.query, search.region, saver = LazyListState.Saver) { LazyListState() }
    Column(modifier.fillMaxSize()) {
        Text(
            text = pluralStringResource(R.plurals.cities_found, cities.size, cities.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (cities.isEmpty()) {
            NoCityFound()
        } else {
            LazyColumn(Modifier.fillMaxSize(), list) {
                itemsIndexed(cities, key = { _, city -> city.id }) { index, city ->
                    val isFirstOther = index == search.chosenCount
                    if (isFirstOther && index > 0) HorizontalDivider()
                    CityChoice(
                        city = city,
                        now = now,
                        locale = locale,
                        isChosen = city.id in chosen,
                        onChoose = { onChoose(city, it) },
                        search = search,
                        initial = city.initialIn(locale).takeIf {
                            isFirstOther ||
                                (index > search.chosenCount && it != cities[index - 1].initialIn(locale))
                        }
                    )
                }
            }
        }
    }
}

private fun City.initialIn(locale: Locale) = searchable(nameIn(locale)).take(1).uppercase(Locale.ROOT)

/** The [initial] is shown on the left of the first city that has it, in the alphabetical part of the list. */
@Composable
private fun CityChoice(
    city: City,
    now: Long,
    locale: Locale,
    isChosen: Boolean,
    onChoose: (Boolean) -> Unit,
    search: Search,
    initial: String?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(isChosen, role = Role.Checkbox, onValueChange = onChoose)
            .heightIn(min = 72.dp)
            .padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (search.query.isBlank()) {
            Text(
                text = initial.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp).clearAndSetSemantics {}
            )
        }
        CityText(city.nameIn(locale), city.countryIn(locale), Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(clockTime(now, city.zone), style = MaterialTheme.typography.bodyLarge)
            Text(
                // Answers in the same terms as the search.
                text = parseOffset(search.query)?.let(::formatUtcOffset)
                    ?: LocalContext.current.offsetText(city.zone, now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ChosenMark(isChosen)
    }
}

@Composable
private fun ChosenMark(isChosen: Boolean) {
    val radius by animateDpAsState(if (isChosen) 12.dp else 20.dp)
    val color by animateColorAsState(
        MaterialTheme.colorScheme.run { if (isChosen) primary else secondaryContainer }
    )
    Surface(
        shape = RoundedCornerShape(radius),
        color = color,
        contentColor = MaterialTheme.colorScheme.run { if (isChosen) onPrimary else onSecondaryContainer }
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(if (isChosen) R.drawable.ic_check else R.drawable.ic_add), null)
        }
    }
}

@Composable
private fun NoCityFound() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_no_place),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp)
        )
        Text(stringResource(R.string.no_city_found), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.no_city_found_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ClockCount(count: Int, onDone: () -> Unit) {
    val isTablet = windowLayout().isTablet
    Surface(color = MaterialTheme.colorScheme.run { if (isTablet) surface else surfaceContainer }) {
        if (isTablet) HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Above the keyboard, so that several cities can be found and added in a row.
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pluralStringResource(R.plurals.clocks_count, count, count),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            BigButton(onDone, height = 56.dp) {
                Text(
                    text = stringResource(R.string.done),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    }
}
