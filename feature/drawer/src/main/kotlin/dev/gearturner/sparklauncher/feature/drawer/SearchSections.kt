package dev.gearturner.sparklauncher.feature.drawer

import dev.gearturner.sparklauncher.core.design.LauncherTokens
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.steadyShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.apps.LaunchRequest
import dev.gearturner.sparklauncher.core.model.IconSource
import dev.gearturner.sparklauncher.core.ui.rememberIcon
import dev.gearturner.sparklauncher.feature.search.SearchResults

private val RowIconSize = 40.dp

/** the calculator answer sits above apps because a typed sum is never looking for an app */
internal fun LazyGridScope.calculatorRow(expression: String, result: String): Int {
    item(key = "calc", span = { GridItemSpan(maxLineSpan) }) {
        val context = LocalContext.current
        val label = stringResource(R.string.search_copy_result)
        ResultRow(
            index = 0,
            count = 1,
            title = result,
            subtitle = stringResource(R.string.search_calculator_subtitle, expression),
            highlighted = false,
            leading = { VectorIcon(SparkSymbols.Calculate) },
            onClick = { copyToClipboard(context, label, result) },
        )
    }
    return 1
}

/**
 * shortcuts, contacts, and settings as full width rows below the apps. [topHit] is set when no app
 * matched, so the first row here is the one the go key opens and gets the highlight.
 */
/** [webQuery] is the query the web row offers to hand off, or null when that row is off or has no app to go to */
internal fun LazyGridScope.searchSections(results: SearchResults, topHit: TopHit?, webQuery: String?, viewModel: DrawerViewModel, rhythm: DrawerRhythm) {
    if (results.shortcuts.isNotEmpty()) {
        with(rhythm) { piece("shortcuts", top = 0.dp, bottom = RowEdge) }
        header("h_shortcuts", R.string.search_section_shortcuts)
        itemsIndexed(results.shortcuts, key = { _, hit -> "s_${hit.shortcut.key}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, hit ->
            ResultRow(
                index = index,
                count = results.shortcuts.size,
                title = hit.shortcut.menuLabel,
                subtitle = hit.appLabel,
                highlighted = topHit == TopHit.Shortcut(hit),
                leading = {
                    val icon = rememberIcon(IconSource.Shortcut(hit.shortcut.key, hit.owner), RowIconSize)
                    if (icon != null) Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(RowIconSize))
                    else Box(Modifier.size(RowIconSize))
                },
                onClick = { viewModel.openShortcut(hit, LaunchRequest()) },
            )
        }
    }
    if (results.contacts.isNotEmpty()) {
        with(rhythm) { piece("contacts", top = 0.dp, bottom = RowEdge) }
        header("h_contacts", R.string.search_section_contacts)
        itemsIndexed(results.contacts, key = { _, hit -> "c_${hit.lookupUri}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, hit ->
            ResultRow(
                index = index,
                count = results.contacts.size,
                title = hit.name,
                subtitle = null,
                highlighted = topHit == TopHit.Contact(hit),
                leading = { Monogram(hit.name) },
                onClick = { viewModel.openContact(hit) },
            )
        }
    }
    if (results.settings.isNotEmpty()) {
        with(rhythm) { piece("settings", top = 0.dp, bottom = RowEdge) }
        header("h_settings", R.string.search_section_settings)
        itemsIndexed(results.settings, key = { _, hit -> "t_${hit.action}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, hit ->
            ResultRow(
                index = index,
                count = results.settings.size,
                title = hit.title,
                subtitle = null,
                highlighted = topHit == TopHit.Setting(hit),
                leading = { VectorIcon(SparkSymbols.Settings) },
                onClick = { viewModel.openSetting(hit) },
            )
        }
    }
    // last, so it is only the top hit when nothing on the phone matched
    if (webQuery != null) {
        with(rhythm) { piece("web", top = 0.dp, bottom = RowEdge) }
        header("h_web", R.string.search_section_web)
        item(key = "web", span = { GridItemSpan(maxLineSpan) }) {
            ResultRow(
                index = 0,
                count = 1,
                title = stringResource(R.string.search_web_for, webQuery),
                subtitle = null,
                highlighted = topHit == TopHit.Web(webQuery),
                leading = { VectorIcon(SparkSymbols.Search) },
                onClick = { viewModel.searchWeb(webQuery) },
            )
        }
    }
}

private fun LazyGridScope.header(key: String, title: Int) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            // the rhythm spaces the heading from what is above; below it, the first row keeps half a segment gap itself
            modifier = Modifier.padding(start = 16.dp, bottom = LauncherTokens.DrawerHeadingGap - RowEdge),
        )
    }
}

/**
 * one result in its section's segmented group. the row enter would open is shown selected, with the
 * filled look material gives a chosen row, and like every spark row it keeps its shape while held.
 */
@Composable
private fun ResultRow(
    index: Int,
    count: Int,
    title: String,
    subtitle: String?,
    highlighted: Boolean,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        selected = highlighted,
        onClick = onClick,
        shapes = steadyShapes(index, count),
        colors = LauncherTokens.drawerRowColors(),
        // the grid lays rows out with no gap, so each row carries half of the group's gap on either side
        modifier = Modifier.padding(horizontal = DrawerRowSideInset, vertical = ListItemDefaults.SegmentedGap / 2),
        leadingContent = leading,
        supportingContent = subtitle?.let { text -> { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * a note under the search bar, boxed like the rows below it so the page reads as one set of rows. it
 * takes no touch, so it carries no press feedback and talkback reads it as plain text.
 */
@Composable
internal fun DrawerNoteRow(title: String, icon: ImageVector, modifier: Modifier = Modifier, summary: String? = null) {
    SegmentedListItem(
        shapes = steadyShapes(0, 1),
        colors = LauncherTokens.drawerRowColors(),
        modifier = modifier,
        leadingContent = { VectorIcon(icon) },
        supportingContent = summary?.let { text -> { Text(text) } },
    ) {
        // a long query must not push the note past a couple of lines
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun VectorIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(RowIconSize)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/** contact photos would need another query per row, so a letter stands in, like the dialer */
@Composable
private fun Monogram(name: String) {
    Box(
        modifier = Modifier
            .size(RowIconSize)
            .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    // android 13 and later confirm the copy themselves, so no toast is added on top
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
