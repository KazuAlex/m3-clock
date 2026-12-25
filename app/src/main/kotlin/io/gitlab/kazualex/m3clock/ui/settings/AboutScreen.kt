// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.changelog.ChangelogScreen
import io.gitlab.kazualex.m3clock.ui.changelog.installedVersion
import io.gitlab.kazualex.m3clock.ui.components.AnimatedPages
import io.gitlab.kazualex.m3clock.ui.components.GroupTitle
import io.gitlab.kazualex.m3clock.ui.components.Logo
import io.gitlab.kazualex.m3clock.ui.components.OptionRow
import io.gitlab.kazualex.m3clock.ui.components.Page
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.components.slideThrough
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme

/** The licenses whose text comes with the app, as most of them ask. */
internal enum class License(val title: String, @RawRes val text: Int) {
    Agpl("GNU AGPL v3", R.raw.license_agpl),
    Apache("Apache 2.0", R.raw.license_apache),
    LibYuv("BSD", R.raw.license_libyuv),
    Unicode("Unicode License v3", R.raw.license_unicode)
}

private class Library(val name: String, val authors: String, val license: License)

private val LIBRARIES = listOf(
    Library("AndroidX, Jetpack Compose", "Android Open Source Project", License.Apache),
    Library("Kotlin, kotlinx", "JetBrains", License.Apache),
    Library("ZXing", "ZXing authors", License.Apache),
    Library("Guava, Dagger", "Google", License.Apache),
    Library("LibYuv", "LibYuv Project Authors", License.LibYuv)
)

private const val REPOSITORY = "gitlab.com/KazuAlex/m3-clock"

private enum class AboutPage { Main, Changelog, License }

/** Where the app comes from, and the work of others it is made with. */
@Composable
internal fun AboutScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableStateOf(AboutPage.Main) }
    var license by rememberSaveable { mutableStateOf(License.Agpl) }
    val scroll = rememberScrollState()
    AnimatedPages(page, modifier, transform = { _, to -> slideThrough(to != AboutPage.Main) }) { shown ->
        when (shown) {
            AboutPage.Main -> MainAbout(
                scroll = scroll,
                onOpenChangelog = { page = AboutPage.Changelog },
                onOpenLicense = {
                    license = it
                    page = AboutPage.License
                },
                onClose = onClose
            )

            AboutPage.Changelog -> ChangelogScreen(onClose = { page = AboutPage.Main })

            AboutPage.License -> LicenseScreen(license, onClose = { page = AboutPage.Main })
        }
    }
}

@Composable
private fun MainAbout(
    scroll: ScrollState,
    onOpenChangelog: () -> Unit,
    onOpenLicense: (License) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    Page(stringResource(R.string.about), onClose, scroll = scroll) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AppHeader()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OpenRow(
                    icon = R.drawable.ic_history,
                    title = stringResource(R.string.whats_new),
                    subtitle = stringResource(R.string.whats_new_text),
                    shape = groupShape(0, 4),
                    onOpen = onOpenChangelog
                )
                LinkRow(R.drawable.ic_code, R.string.source_code, REPOSITORY, "https://$REPOSITORY", groupShape(1, 4))
                LinkRow(
                    icon = R.drawable.ic_bug_report,
                    title = R.string.report_problem,
                    subtitle = stringResource(R.string.report_problem_text),
                    url = "https://$REPOSITORY/-/issues",
                    shape = groupShape(2, 4)
                )
                LicenseRow(
                    title = stringResource(R.string.license),
                    subtitle = stringResource(R.string.about_license),
                    shape = groupShape(3, 4),
                    onOpen = { onOpenLicense(License.Agpl) }
                )
            }
            Group(R.string.credits) {
                LinkRow(
                    icon = R.drawable.ic_world,
                    title = R.string.credit_cities,
                    subtitle = stringResource(R.string.credit_cities_text),
                    url = "https://www.geonames.org",
                    shape = groupShape(0, 5)
                )
                LinkRow(
                    icon = R.drawable.ic_description,
                    title = R.string.credit_cities_license,
                    subtitle = "Creative Commons BY 4.0",
                    url = "https://creativecommons.org/licenses/by/4.0/",
                    shape = groupShape(1, 5)
                )
                LicenseRow(
                    title = stringResource(R.string.credit_city_names),
                    subtitle = "Unicode CLDR, ${License.Unicode.title}",
                    shape = groupShape(2, 5),
                    onOpen = { onOpenLicense(License.Unicode) }
                )
                LinkRow(
                    icon = R.drawable.ic_translate,
                    title = R.string.credit_city_names,
                    subtitle = "Wikidata, CC0",
                    url = "https://www.wikidata.org",
                    shape = groupShape(3, 5)
                )
                LinkRow(
                    icon = R.drawable.ic_palette,
                    title = R.string.credit_icons,
                    subtitle = "Material Symbols, Google, Apache 2.0",
                    url = "https://fonts.google.com/icons",
                    shape = groupShape(4, 5)
                )
            }
            Group(R.string.libraries) {
                LIBRARIES.forEachIndexed { index, library ->
                    LicenseRow(
                        title = library.name,
                        subtitle = "${library.authors}, ${library.license.title}",
                        shape = groupShape(index, LIBRARIES.size),
                        onOpen = { onOpenLicense(library.license) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppHeader() {
    val context = LocalContext.current
    val version = remember(context) { context.installedVersion().name }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Logo(Modifier.size(96.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            text = stringResource(R.string.version, version) + "\n© 2026 KazuAlex",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.warranty_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun Group(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        GroupTitle(stringResource(title), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp))
        content()
    }
}

@Composable
private fun LinkRow(@DrawableRes icon: Int, @StringRes title: Int, subtitle: String, url: String, shape: Shape) {
    val browser = LocalUriHandler.current
    OptionRow(
        icon = icon,
        title = stringResource(title),
        subtitle = subtitle,
        shape = shape,
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer).clickable {
            try {
                browser.openUri(url)
            } catch (_: IllegalArgumentException) {
                // A phone without a browser: there is nothing to open.
            }
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = stringResource(R.string.opens_in_browser),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LicenseRow(title: String, subtitle: String, shape: Shape, onOpen: () -> Unit) =
    OpenRow(R.drawable.ic_description, title, subtitle, shape, onOpen)

@Composable
private fun OpenRow(@DrawableRes icon: Int, title: String, subtitle: String, shape: Shape, onOpen: () -> Unit) {
    OptionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        shape = shape,
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onOpen)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LicenseScreen(license: License, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val resources = LocalResources.current
    val paragraphs = remember(resources, license) {
        paragraphsOf(resources.openRawResource(license.text).bufferedReader().use { it.readText() })
    }
    Page(license.title, onClose) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** Undoes the line breaks of a text laid out for 80 columns. */
internal fun paragraphsOf(text: String) = text.trim()
    .split(Regex("\n\\s*\n"))
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() } }

@PreviewLightDark
@Composable
private fun AboutPreview() {
    M3ClockTheme { AboutScreen(onClose = {}) }
}
