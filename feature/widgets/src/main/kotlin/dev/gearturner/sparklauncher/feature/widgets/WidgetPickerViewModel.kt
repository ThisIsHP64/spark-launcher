package dev.gearturner.sparklauncher.feature.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.data.AppOverridesRepository
import dev.gearturner.sparklauncher.core.data.labelFor
import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** one app's widgets, headed by the app's name and icon */
data class WidgetGroup(
    val appLabel: String,
    /** a launchable activity of the app for its icon, or null for apps with no icon of their own */
    val appKey: AppKey?,
    val widgets: List<WidgetProvider>,
)

/**
 * everything the picker lists, tagged with the app filter and search it was built for. the list
 * jumps to the top when these change, and only then, so a stale list from the last time the
 * picker was open never leaves it scrolled partway down.
 */
data class PickerContent(
    val packageFilter: String? = null,
    val query: String = "",
    /** widgets whose setup screen builds a new widget, shown above the list as create entries */
    val creators: List<WidgetProvider> = emptyList(),
    val groups: List<WidgetGroup> = emptyList(),
)

@HiltViewModel
class WidgetPickerViewModel @Inject constructor(
    widgets: WidgetRepository,
    apps: AppsRepository,
    overrides: AppOverridesRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val packageFilter = MutableStateFlow<String?>(null)

    // one flow for both lists, so they and their tag always change together
    val content: StateFlow<PickerContent> = combine(
        widgets.providers,
        apps.apps,
        overrides.overrides,
        query,
        packageFilter,
    ) { providers, installed, appOverrides, q, filter ->
        val apps = installed.orEmpty()
        // headers use the name the user gave the app, the same one the drawer and home show
        val labels = apps.map { it.key to appOverrides.labelFor(it.key, it.label) }
        pickerContent(providers, labels, q, filter, hiddenOwners(appOverrides), renamedOwners(apps, appOverrides))
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PickerContent())

    fun setQuery(value: String) {
        query.value = value.take(64)
    }

    fun setPackageFilter(packageName: String?) {
        packageFilter.value = packageName
    }
}

/** the package and profile a widget belongs to, which is what hiding an app keys on here */
internal typealias OwnerKey = Pair<String, Long>

/**
 * widgets belong to the package, not to one launcher activity, so hiding any activity of a package
 * hides all of its widgets in that profile rather than leaking the app through the picker.
 */
internal fun hiddenOwners(overrides: Map<AppKey, AppOverride>): Set<OwnerKey> =
    overrides.values.filter { it.hidden }.map { it.key.packageName to it.key.userSerial }.toSet()

/** an app's system name and the name the user gave it */
internal data class Rename(val from: String, val to: String)

/** the renamed apps by package and profile, for widgets that carry the app's name as their own */
internal fun renamedOwners(installed: List<AppInfo>, overrides: Map<AppKey, AppOverride>): Map<OwnerKey, Rename> =
    installed.mapNotNull { app ->
        overrides[app.key]?.customLabel?.let { (app.key.packageName to app.key.userSerial) to Rename(app.label, it) }
    }.toMap()

/**
 * a widget with no name of its own is given its app's system name by android, so it would keep the
 * old name after a rename. only a label that is exactly the app's system name is replaced, so a
 * widget that names itself, such as a clock, keeps its own name.
 */
internal fun WidgetProvider.renamedBy(renames: Map<OwnerKey, Rename>): WidgetProvider {
    val rename = renames[key.packageName to key.userSerial] ?: return this
    return if (label == rename.from) copy(label = rename.to) else this
}

/** builds both lists for one filter and search, tagged with them, leaving out hidden apps */
internal fun pickerContent(
    providers: List<WidgetProvider>,
    appLabels: List<Pair<AppKey, String>>,
    query: String,
    packageFilter: String?,
    hiddenOwners: Set<OwnerKey> = emptySet(),
    renames: Map<OwnerKey, Rename> = emptyMap(),
): PickerContent {
    val visible = providers
        .filterNot { (it.key.packageName to it.key.userSerial) in hiddenOwners }
        .let { list -> if (renames.isEmpty()) list else list.map { it.renamedBy(renames) } }
    return PickerContent(
        packageFilter = packageFilter,
        query = query,
        creators = createEntries(visible, query, packageFilter),
        groups = groupWidgets(visible, appLabels, query, packageFilter),
    )
}

/** groups by app and profile, sorts apps and widgets by name, and filters by app or widget name */
internal fun groupWidgets(
    providers: List<WidgetProvider>,
    appLabels: List<Pair<AppKey, String>>,
    query: String,
    packageFilter: String?,
): List<WidgetGroup> {
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    val needle = query.trim().lowercase(Locale.ROOT)
    return providers
        // a provider that asks to be hidden is either reached through its create entry or not at all
        .filter { !it.hiddenFromPicker && (packageFilter == null || it.key.packageName == packageFilter) }
        .groupBy { it.key.packageName to it.key.userSerial }
        .map { (owner, widgets) ->
            val app = appLabels.firstOrNull { it.first.packageName == owner.first && it.first.userSerial == owner.second }
            WidgetGroup(
                appLabel = app?.second ?: widgets.first().label,
                appKey = app?.first,
                widgets = widgets.sortedWith { a, b -> collator.compare(a.label, b.label) },
            )
        }
        .mapNotNull { group ->
            if (needle.isEmpty() || group.appLabel.lowercase(Locale.ROOT).contains(needle)) return@mapNotNull group
            val matching = group.widgets.filter { it.label.lowercase(Locale.ROOT).contains(needle) }
            if (matching.isEmpty()) null else group.copy(widgets = matching)
        }
        .sortedWith { a, b -> collator.compare(a.appLabel, b.appLabel) }
}

/**
 * the one app whose create screen gets an entry. the card's text names gemini, so another app
 * answering the same create action is left out rather than shown under that name
 */
internal const val GEMINI_WIDGET_PACKAGE = "com.google.android.apps.yourwidget"

/** create entries matching the app filter and search, sorted by name */
internal fun createEntries(
    providers: List<WidgetProvider>,
    query: String,
    packageFilter: String?,
): List<WidgetProvider> {
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    val needle = query.trim().lowercase(Locale.ROOT)
    return providers
        .filter { it.creates && it.key.packageName == GEMINI_WIDGET_PACKAGE }
        .filter { packageFilter == null || it.key.packageName == packageFilter }
        .filter { needle.isEmpty() || it.label.lowercase(Locale.ROOT).contains(needle) }
        // one app can be installed in several profiles; the first profile's entry is enough
        .distinctBy { it.key.packageName to it.key.className }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
}
