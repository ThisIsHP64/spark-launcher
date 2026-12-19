package dev.gearturner.sparklauncher.feature.drawer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import dev.gearturner.sparklauncher.core.design.SparkEmptyNote
import dev.gearturner.sparklauncher.core.design.SparkSwitch
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.steadyShapes

/**
 * the work tab's pause switch, as one segmented row like the search results. the whole row is the
 * touch target and reads as a switch, the same way the settings toggles do.
 */
/** returns the one item it adds, like every builder that leads a tab */
internal fun LazyGridScope.workPauseRow(paused: Boolean, onPausedChange: (Boolean) -> Unit): Int {
    item(key = "work_pause", span = { GridItemSpan(maxLineSpan) }) {
        val haptics = LocalHapticFeedback.current
        val on = !paused
        SegmentedListItem(
            onClick = {
                haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onPausedChange(on)
            },
            shapes = steadyShapes(0, 1),
            colors = LauncherTokens.drawerRowColors(),
            modifier = ProfileRowModifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(on)
            },
            leadingContent = { VectorIcon(SparkSymbols.Work) },
            // the row handles the tap, so the switch only shows the state
            trailingContent = { SparkSwitch(on) },
            supportingContent = if (paused) {
                { Text(stringResource(R.string.drawer_work_paused_summary)) }
            } else {
                null
            },
        ) {
            Text(stringResource(R.string.drawer_work_apps), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    return 1
}

/** one private space action in its segmented group */
// the symbol is read when the row composes, since the symbols come from resources
private class PrivateAction(val title: Int, val icon: @Composable () -> ImageVector, val confirm: Boolean, val onClick: () -> Unit)

/**
 * the private tab's actions above its apps: lock, the system's private space settings where it
 * offers them, and installing apps into the space.
 */
internal fun LazyGridScope.privateSpaceRows(
    hasSettings: Boolean,
    onLock: () -> Unit,
    onSettings: () -> Unit,
    onInstall: () -> Unit,
): Int {
    val actions = listOfNotNull(
        PrivateAction(R.string.drawer_private_lock, { SparkSymbols.Lock }, confirm = true, onClick = onLock),
        PrivateAction(R.string.drawer_private_settings, { SparkSymbols.Settings }, confirm = false, onClick = onSettings).takeIf { hasSettings },
        PrivateAction(R.string.drawer_private_install, { SparkSymbols.Add }, confirm = false, onClick = onInstall),
    )
    actions.forEachIndexed { index, action ->
        item(key = "private_${action.title}", span = { GridItemSpan(maxLineSpan) }) {
            ActionRow(index, actions.size, stringResource(action.title), action.icon(), action.confirm, action.onClick)
        }
    }
    return actions.size
}

/** what a locked private space shows instead of its apps: nothing private, only the way back in */
internal fun LazyGridScope.privateSpaceLocked(onUnlock: () -> Unit): Int {
    item(key = "private_locked", span = { GridItemSpan(maxLineSpan) }) {
        val haptics = LocalHapticFeedback.current
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            SparkEmptyNote(stringResource(R.string.drawer_private_locked))
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onUnlock()
                },
            ) { Text(stringResource(R.string.drawer_private_unlock)) }
        }
    }
    return 1
}

/**
 * the search result that reveals a private space the user asked the system to hide while locked.
 * it shows only when the query names the space, so the space stays out of sight otherwise.
 */
internal fun LazyGridScope.privateSpaceHit(onUnlock: () -> Unit): Int {
    item(key = "private_hit", span = { GridItemSpan(maxLineSpan) }) {
        ActionRow(0, 1, stringResource(R.string.drawer_private_space), SparkSymbols.LockOpen, confirm = true, onClick = onUnlock)
    }
    return 1
}

/** true when [query] is the start of the private space's name, ignoring case and spacing */
internal fun namesPrivateSpace(query: String, name: String): Boolean {
    val typed = query.trim()
    if (typed.length < MIN_PRIVATE_QUERY) return false
    return name.startsWith(typed, ignoreCase = true) || name.split(' ').any { it.startsWith(typed, ignoreCase = true) }
}

// short enough to find the space quickly, long enough that a stray letter never reveals it
private const val MIN_PRIVATE_QUERY = 3

@Composable
private fun ActionRow(index: Int, count: Int, title: String, icon: ImageVector, confirm: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    SegmentedListItem(
        onClick = {
            if (confirm) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        shapes = steadyShapes(index, count),
        colors = LauncherTokens.drawerRowColors(),
        modifier = ProfileRowModifier,
        leadingContent = { VectorIcon(icon) },
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// the grid lays rows out with no gap, so each row carries half of the group's gap on either side, like the search results
private val ProfileRowModifier = Modifier.padding(horizontal = DrawerRowSideInset, vertical = ListItemDefaults.SegmentedGap / 2)
