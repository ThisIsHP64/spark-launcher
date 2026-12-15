package dev.gearturner.sparklauncher.feature.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.model.AppKey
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
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val packageFilter = MutableStateFlow<String?>(null)

    // one flow for both lists, so they and their tag always change together
    val content: StateFlow<PickerContent> = combine(
        widgets.providers,
        apps.apps,
        query,
        packageFilter,
    ) { providers, installed, q, filter ->
        pickerContent(providers, installed.orEmpty().map { it.key to it.label }, q, filter)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PickerContent())

    fun setQuery(value: String) {
        query.value = value.take(64)
    }

    fun setPackageFilter(packageName: String?) {
        packageFilter.value = packageName
    }
}

/** builds both lists for one filter and search, tagged with them */
internal fun pickerContent(
    providers: List<WidgetProvider>,
    appLabels: List<Pair<AppKey, String>>,
    query: String,
    packageFilter: String?,
): PickerContent = PickerContent(
    packageFilter = packageFilter,
    query = query,
    creators = createEntries(providers, query, packageFilter),
    groups = groupWidgets(providers, appLabels, query, packageFilter),
)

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
