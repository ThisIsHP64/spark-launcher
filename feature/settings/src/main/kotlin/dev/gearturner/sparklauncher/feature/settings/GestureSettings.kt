package dev.gearturner.sparklauncher.feature.settings

import dev.gearturner.sparklauncher.core.design.SparkSymbols
import dev.gearturner.sparklauncher.core.design.Choice
import dev.gearturner.sparklauncher.core.design.SparkGroup
import dev.gearturner.sparklauncher.core.design.SparkTokens
import dev.gearturner.sparklauncher.core.design.toggle
import dev.gearturner.sparklauncher.core.design.ToggleRow
import dev.gearturner.sparklauncher.core.design.RowModifier
import dev.gearturner.sparklauncher.core.design.RowAlignment
import dev.gearturner.sparklauncher.core.design.groupRowColors
import dev.gearturner.sparklauncher.core.design.SparkChoiceDialog
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.apps.SparkAccessibility
import dev.gearturner.sparklauncher.core.model.Gesture
import dev.gearturner.sparklauncher.core.model.GestureAction
import dev.gearturner.sparklauncher.core.model.GestureBinding
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.ui.AppChoiceIcon

/** actions in the order the chooser lists them, roughly from most to least common */
private val ActionOrder = listOf(
    GestureAction.NONE,
    GestureAction.OPEN_DRAWER,
    GestureAction.OPEN_SEARCH,
    GestureAction.NOTIFICATIONS,
    GestureAction.QUICK_SETTINGS,
    GestureAction.LOCK_SCREEN,
    GestureAction.RECENTS,
    GestureAction.OPEN_APP,
    GestureAction.SPARK_SETTINGS,
)

internal fun LazyListScope.gesturesPage(settings: LauncherSettings, viewModel: SettingsViewModel) {
    item { ServiceCard(settings, viewModel) }
    item {
        SparkGroup {
            Gesture.entries.forEach { gesture ->
                // keyed so each row keeps its own dialog state when the list above it changes
                entry(key = gesture.name) { shapes -> GestureRow(gesture, settings, viewModel, shapes) }
            }
        }
    }
}

/** shown only while a chosen gesture needs the service and it is off, with a way to turn it on */
@Composable
private fun ServiceCard(settings: LauncherSettings, viewModel: SettingsViewModel) {
    val enabled by viewModel.serviceEnabled.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSystemState()
        onPauseOrDispose { }
    }
    if (enabled || !settings.gestures.needsAccessibilityService) return
    AccessCard(
        icon = SparkSymbols.TouchApp,
        title = stringResource(R.string.settings_service_title),
        body = stringResource(R.string.settings_service_body),
        action = stringResource(R.string.settings_service_open),
        intent = SparkAccessibility::settingsIntent,
    )
}

@Composable
private fun GestureRow(gesture: Gesture, settings: LauncherSettings, viewModel: SettingsViewModel, shapes: ListItemShapes) {
    var choosing by remember { mutableStateOf(false) }
    var pickingApp by remember { mutableStateOf(false) }
    val binding = settings.gestures.bindingFor(gesture)
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    val appLabel = binding.app?.let { key -> apps.firstOrNull { it.key == key }?.label }
    val current = if (binding.action == GestureAction.OPEN_APP && appLabel != null) {
        stringResource(R.string.gesture_action_open_named_app, appLabel)
    } else {
        actionTitle(binding.action, settings.homeMode)
    }
    SegmentedListItem(
        onClick = { choosing = true },
        shapes = shapes,
        colors = groupRowColors(),
        modifier = RowModifier,
        verticalAlignment = RowAlignment,
        supportingContent = { Text(current) },
    ) { Text(gestureTitle(gesture)) }
    val save: (GestureBinding) -> Unit = { next -> viewModel.update { it.copy(gestures = it.gestures.with(gesture, next)) } }
    if (choosing) {
        // in home only mode the drawer is search only, so its entry would just repeat open search
        val homeOnly = settings.homeMode == HomeMode.HOME_ONLY
        val actions = if (homeOnly) ActionOrder - GestureAction.OPEN_DRAWER else ActionOrder
        val selected = if (homeOnly && binding.action == GestureAction.OPEN_DRAWER) GestureAction.OPEN_SEARCH else binding.action
        val serviceHint = stringResource(R.string.gesture_needs_service_hint)
        SparkChoiceDialog(
            title = gestureTitle(gesture),
            choices = actions.map { action ->
                Choice(action, actionTitle(action, settings.homeMode), supporting = serviceHint.takeIf { action.needsAccessibilityService })
            },
            selected = selected,
            onSelect = { action ->
                choosing = false
                if (action == GestureAction.OPEN_APP) pickingApp = true else save(GestureBinding(action))
            },
            onDismiss = { choosing = false },
        )
    }
    if (pickingApp) {
        SparkChoiceDialog(
            title = stringResource(R.string.gesture_pick_app),
            choices = apps.map { app ->
                Choice(app.key, app.label, leading = { AppChoiceIcon(app.key) })
            },
            selected = binding.app,
            onSelect = { key ->
                pickingApp = false
                save(GestureBinding(GestureAction.OPEN_APP, key))
            },
            onDismiss = { pickingApp = false },
        )
    }
}

@Composable
private fun gestureTitle(gesture: Gesture): String = stringResource(
    when (gesture) {
        Gesture.SWIPE_UP -> R.string.gesture_swipe_up
        Gesture.SWIPE_DOWN -> R.string.gesture_swipe_down
        Gesture.TWO_FINGER_SWIPE_UP -> R.string.gesture_two_finger_up
        Gesture.TWO_FINGER_SWIPE_DOWN -> R.string.gesture_two_finger_down
        Gesture.DOUBLE_TAP -> R.string.gesture_double_tap
        Gesture.HOME_PRESS -> R.string.gesture_home_press
    },
)

@Composable
private fun actionTitle(action: GestureAction, mode: HomeMode): String = stringResource(
    when (action) {
        GestureAction.NONE -> R.string.gesture_action_none
        // the drawer is search only in home only mode, and the label says what will actually open
        GestureAction.OPEN_DRAWER -> if (mode == HomeMode.HOME_ONLY) R.string.gesture_action_search else R.string.gesture_action_drawer
        GestureAction.OPEN_SEARCH -> R.string.gesture_action_search
        GestureAction.NOTIFICATIONS -> R.string.gesture_action_notifications
        GestureAction.QUICK_SETTINGS -> R.string.gesture_action_quick_settings
        GestureAction.LOCK_SCREEN -> R.string.gesture_action_lock
        GestureAction.RECENTS -> R.string.gesture_action_recents
        GestureAction.OPEN_APP -> R.string.gesture_action_open_app
        GestureAction.SPARK_SETTINGS -> R.string.gesture_action_spark_settings
    },
)

internal fun LazyListScope.searchPage(settings: LauncherSettings, viewModel: SettingsViewModel) {
    item {
        SparkGroup {
            toggle(
                title = stringResource(R.string.settings_search_shortcuts),
                summary = stringResource(R.string.settings_search_shortcuts_summary),
                checked = settings.searchShortcuts,
            ) { on -> viewModel.update { it.copy(searchShortcuts = on) } }
            toggle(
                title = stringResource(R.string.settings_search_settings),
                summary = stringResource(R.string.settings_search_settings_summary),
                checked = settings.searchSettings,
            ) { on -> viewModel.update { it.copy(searchSettings = on) } }
            toggle(
                title = stringResource(R.string.settings_search_web),
                summary = stringResource(R.string.settings_search_web_summary),
                checked = settings.searchWeb,
            ) { on -> viewModel.update { it.copy(searchWeb = on) } }
            entry { shapes -> ContactsRow(settings, viewModel, shapes) }
        }
    }
}

/**
 * contacts are off until the user both turns them on and grants access. the reason is shown
 * before the system prompt, so the permission is never asked for without context.
 */
@Composable
private fun ContactsRow(settings: LauncherSettings, viewModel: SettingsViewModel, shapes: ListItemShapes) {
    val granted by viewModel.contactsGranted.collectAsStateWithLifecycle()
    var explaining by remember { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSystemState()
        onPauseOrDispose { }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        viewModel.refreshSystemState()
        if (ok) viewModel.update { it.copy(searchContacts = true) }
    }
    ToggleRow(
        title = stringResource(R.string.settings_search_contacts),
        summary = stringResource(
            if (settings.searchContacts && !granted) R.string.settings_search_contacts_revoked else R.string.settings_search_contacts_summary,
        ),
        checked = settings.searchContacts && granted,
        shapes = shapes,
    ) { on ->
        when {
            !on -> viewModel.update { it.copy(searchContacts = false) }
            granted -> viewModel.update { it.copy(searchContacts = true) }
            else -> explaining = true
        }
    }
    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            // the same color as the choice dialogs, so every settings dialog reads as one family
            containerColor = SparkTokens.PageColor,
            title = { Text(stringResource(R.string.settings_search_contacts)) },
            text = { Text(stringResource(R.string.settings_search_contacts_explain)) },
            confirmButton = {
                // dialog actions are text buttons, with the confirming one at the trailing edge
                TextButton(onClick = {
                    explaining = false
                    request.launch(Manifest.permission.READ_CONTACTS)
                }) { Text(stringResource(R.string.settings_continue)) }
            },
            dismissButton = { TextButton(onClick = { explaining = false }) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }
}
