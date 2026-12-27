// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.windowLayout
import kotlinx.coroutines.launch

/** Spreads its content over the height, or scrolls when it is too tall: small screen, large text, landscape. */
@Composable
fun SpreadColumn(
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Vertical = SpaceBetweenAtLeast(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = arrangement,
            content = content
        )
    }
}

/** With no less than [spacing] between two items, unlike [Arrangement.SpaceBetween]. */
class SpaceBetweenAtLeast(override val spacing: Dp) : Arrangement.Vertical by Arrangement.SpaceBetween {
    override fun toString() = "SpaceBetweenAtLeast($spacing)"
}

/**
 * A bottom sheet that opens fully, with a title. On a tablet, a dialog in the middle. With a [subtitle], it also has a
 * button to close it.
 */
// The content starts again when a phone is unfolded: the sheets keep nothing for themselves.
@Suppress("ktlint:compose:content-slot-reused")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    dialogWidth: Dp = 480.dp,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    if (windowLayout().isTablet) {
        BasicAlertDialog(onDismiss, modifier.width(dialogWidth), DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                SheetContent(title, subtitle, onDismiss, Modifier.padding(vertical = 24.dp)) { content(onDismiss) }
            }
        }
        return
    }
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState
    ) {
        val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
        SheetContent(title, subtitle, close, Modifier.padding(bottom = 16.dp)) { content(close) }
    }
}

@Composable
private fun SheetContent(
    title: String,
    subtitle: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.verticalScroll(rememberScrollState()).then(modifier)) {
        Row(Modifier.padding(start = 24.dp, end = if (subtitle == null) 24.dp else 12.dp, bottom = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (subtitle != null) {
                IconButton(onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
            }
        }
        content()
    }
}

/** Covers the whole tablet, from the pane it is called in. */
@Composable
fun CoverScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    Dialog(onDismiss, properties) { Box(Modifier.fillMaxSize()) { content() } }
}

/** The title of a page, or of a pane on a tablet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isTablet = windowLayout().isTablet
    val start = if (navigationIcon == null) 8.dp else 4.dp
    TopAppBar(
        title = {
            val style = if (isTablet) MaterialTheme.typography.headlineSmall else LocalTextStyle.current
            Text(
                text = title,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = style.fontSize)
            )
        },
        modifier = if (isTablet) modifier.padding(start = start, end = 8.dp, top = 8.dp) else modifier,
        navigationIcon = navigationIcon ?: {},
        actions = actions,
        expandedHeight = if (isTablet) 72.dp else TopAppBarDefaults.TopAppBarExpandedHeight
    )
}

/** Goes back to the page before. */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) {
        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
    }
}

/** A page with a title and a way back, that scrolls. */
@Composable
fun Page(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        modifier = modifier,
        topBar = { PageTopBar(title, navigationIcon = { BackButton(onClose) }) }
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(innerPadding),
            content = content
        )
    }
}
