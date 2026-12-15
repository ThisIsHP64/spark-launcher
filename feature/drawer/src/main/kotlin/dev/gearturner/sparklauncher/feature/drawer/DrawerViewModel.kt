package dev.gearturner.sparklauncher.feature.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.LaunchRequest
import dev.gearturner.sparklauncher.core.apps.LaunchResult
import dev.gearturner.sparklauncher.core.apps.ShortcutsRepository
import dev.gearturner.sparklauncher.core.data.AddResult
import dev.gearturner.sparklauncher.core.data.AppOverridesRepository
import dev.gearturner.sparklauncher.core.data.ScreenClassSource
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.data.ShortcutPlacement
import dev.gearturner.sparklauncher.core.data.WorkspaceRepository
import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.hiddenPackageOwners
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.icons.IconPackInfo
import dev.gearturner.sparklauncher.core.icons.IconPackRepository
import dev.gearturner.sparklauncher.core.model.CustomIcon
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.ShortcutKey
import dev.gearturner.sparklauncher.core.model.SwipeDirection
import dev.gearturner.sparklauncher.core.model.SwipeTarget
import dev.gearturner.sparklauncher.core.ui.ShortcutChoices
import dev.gearturner.sparklauncher.core.ui.SwipeChoice
import dev.gearturner.sparklauncher.core.ui.resolveSwipe
import dev.gearturner.sparklauncher.core.ui.splitShortcuts
import dev.gearturner.sparklauncher.feature.search.ContactHit
import dev.gearturner.sparklauncher.feature.search.SearchRepository
import dev.gearturner.sparklauncher.feature.search.SearchResults
import dev.gearturner.sparklauncher.feature.search.SettingHit
import dev.gearturner.sparklauncher.feature.search.ShortcutHit
import dev.gearturner.sparklauncher.feature.widgets.WidgetRepository
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** an app as the drawer shows it, with any rename already applied */
data class DrawerEntry(
    val app: AppInfo,
    val hidden: Boolean,
    val renamed: Boolean,
    val customIcon: Boolean = false,
    val swipeUp: SwipeChoice? = null,
    val swipeDown: SwipeChoice? = null,
)

/** the drawer's profile tabs, in the order they are shown and paged */
enum class DrawerTab { PERSONAL, WORK }

data class DrawerUiState(
    val query: String = "",
    /** every visible app when there is no work profile, otherwise only the personal ones */
    val entries: List<DrawerEntry> = emptyList(),
    val workEntries: List<DrawerEntry> = emptyList(),
    /** tabs appear only while a work profile exists, so a phone without one keeps the plain drawer */
    val hasWorkProfile: Boolean = false,
    val tab: DrawerTab = DrawerTab.PERSONAL,
    val settings: LauncherSettings = LauncherSettings(),
    val results: SearchResults = SearchResults(),
    /** columns of the screen class the drawer is on, since each class keeps its own grid */
    val columns: Int = settings.drawerColumns,
) {
    /** a tab left selected after the work profile goes away falls back to the personal list */
    fun entriesFor(tab: DrawerTab): List<DrawerEntry> =
        if (tab == DrawerTab.WORK && hasWorkProfile) workEntries else entries

    /** search stays inside the selected tab, since a work app looks just like its personal twin */
    val shownEntries: List<DrawerEntry> get() = entriesFor(tab)

    /** what the keyboard's go key opens, and so what the drawer highlights */
    val topHit: TopHit? get() = if (query.isBlank()) null else topHitOf(shownEntries, results)
}

/** the single result enter opens: the best app, or when no app matches, the first other result */
sealed interface TopHit {
    data class App(val entry: DrawerEntry) : TopHit
    data class Shortcut(val hit: ShortcutHit) : TopHit
    data class Contact(val hit: ContactHit) : TopHit
    data class Setting(val hit: SettingHit) : TopHit
}

/** follows the order the sections are drawn in, so the highlighted row is always the first one shown */
internal fun topHitOf(entries: List<DrawerEntry>, results: SearchResults): TopHit? =
    entries.firstOrNull()?.let(TopHit::App)
        ?: results.shortcuts.firstOrNull()?.let(TopHit::Shortcut)
        ?: results.contacts.firstOrNull()?.let(TopHit::Contact)
        ?: results.settings.firstOrNull()?.let(TopHit::Setting)

sealed interface DrawerEvent {
    data class LaunchFailed(val label: String) : DrawerEvent
    data object SwipeNotSaved : DrawerEvent
    data class AddedToHome(val result: AddResult) : DrawerEvent
}

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val apps: AppsRepository,
    private val shortcuts: ShortcutsRepository,
    private val shortcutPlacement: ShortcutPlacement,
    private val overrides: AppOverridesRepository,
    private val workspace: WorkspaceRepository,
    private val settingsRepository: SettingsRepository,
    widgets: WidgetRepository,
    private val iconPacks: IconPackRepository,
    private val search: SearchRepository,
    private val screens: ScreenClassSource,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val tab = MutableStateFlow(DrawerTab.PERSONAL)

    @Volatile
    private var latestOverrides: Map<AppKey, AppOverride> = emptyMap()

    // which apps offer widgets, so the menu only shows a widgets entry where it leads somewhere
    private val widgetPackages: StateFlow<Set<Pair<String, Long>>> = widgets.providers
        .map { list -> list.map { it.key.packageName to it.key.userSerial }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    private val events = Channel<DrawerEvent>(Channel.BUFFERED)
    val oneShotEvents: Flow<DrawerEvent> = events.receiveAsFlow()

    // renames change sort order, so sorting happens after overrides apply but not on every keystroke
    private val sortedEntries = combine(apps.apps.filterNotNull(), overrides.overrides.onEach { latestOverrides = it }, shortcuts.pinned) { installed, appOverrides, pinned ->
        val labeled = installed.map { app -> app.copy(label = appOverrides[app.key]?.customLabel ?: app.label) }
        // without host access the pinned list reads empty, so stored shortcut targets are trusted as is
        val knownPins = pinned.takeIf { shortcuts.hasHostPermission }
        val byKey = installed.associateBy { it.key }
        sortApps(labeled).map { app -> app.toEntry(appOverrides[app.key], byKey, appOverrides, knownPins) }
    }.flowOn(Dispatchers.Default)

    private val results = search.results(query)

    private val queryAndTab = combine(query, tab, ::Pair)

    val state: StateFlow<DrawerUiState> = combine(sortedEntries, queryAndTab, settingsRepository.settings, results, screens.screenClass) { sorted, (q, t), s, r, screenClass ->
        val lists = profileLists(sorted, q, tabs = s.drawerProfileTabs)
        // results trail the query by a short debounce; stale ones are dropped rather than shown for the wrong text
        DrawerUiState(
            query = q,
            entries = lists.personal,
            workEntries = lists.work,
            hasWorkProfile = lists.hasWorkProfile,
            tab = t,
            settings = s,
            results = if (r.query == q) r else SearchResults(),
            columns = s.grid(screenClass).drawerColumns,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DrawerUiState())

    fun onQueryChange(value: String) {
        // a cap keeps a pasted wall of text from making every keystroke scan megabytes
        query.value = value.take(MAX_QUERY_LENGTH)
    }

    fun selectTab(value: DrawerTab) {
        tab.value = value
    }

    fun launch(app: AppInfo, request: LaunchRequest) {
        if (apps.launch(app.key, request) is LaunchResult.Failed) {
            events.trySend(DrawerEvent.LaunchFailed(app.label))
        }
    }

    fun open(hit: TopHit) {
        when (hit) {
            is TopHit.App -> launch(hit.entry.app, LaunchRequest())
            is TopHit.Shortcut -> openShortcut(hit.hit, LaunchRequest())
            is TopHit.Contact -> openContact(hit.hit)
            is TopHit.Setting -> openSetting(hit.hit)
        }
    }

    fun openShortcut(hit: ShortcutHit, request: LaunchRequest) {
        if (!search.openShortcut(hit, request)) events.trySend(DrawerEvent.LaunchFailed(hit.shortcut.shortLabel))
    }

    fun openContact(hit: ContactHit) {
        if (!search.openContact(hit)) events.trySend(DrawerEvent.LaunchFailed(hit.name))
    }

    fun openSetting(hit: SettingHit) {
        if (!search.openSetting(hit)) events.trySend(DrawerEvent.LaunchFailed(hit.title))
    }

    fun launchShortcut(shortcut: AppShortcut, request: LaunchRequest) {
        if (shortcuts.launch(shortcut.key, request) is LaunchResult.Failed) {
            events.trySend(DrawerEvent.LaunchFailed(shortcut.shortLabel))
        }
    }

    suspend fun menuShortcuts(app: AppInfo): List<AppShortcut> = shortcuts.menuShortcuts(app.key)

    /** every app a swipe can open except hidden ones, named the way the drawer shows them */
    fun swipeApps(): List<AppInfo> = apps.apps.value.orEmpty()
        .filterNot { latestOverrides[it.key]?.hidden == true }
        .map { it.copy(label = latestOverrides[it.key]?.customLabel ?: it.label) }
        .sortedBy { it.label.lowercase() }

    val hasShortcutAccess: Boolean get() = shortcuts.hasHostPermission

    /** app shortcuts and pinned shortcuts in separate groups, with the ones already on home marked */
    suspend fun swipeShortcuts(): ShortcutChoices =
        splitShortcuts(
            shortcuts.allLaunchable(),
            shortcuts.pinned.value.values,
            workspace.placedShortcutKeys.first(),
            latestOverrides.hiddenPackageOwners(),
        )

    /** a null target clears the swipe; a refused change tells the user instead of looking saved */
    fun setSwipe(owner: AppKey, direction: SwipeDirection, target: SwipeTarget?) {
        viewModelScope.launch {
            if (!shortcutPlacement.bindSwipe(owner, direction, target)) events.trySend(DrawerEvent.SwipeNotSaved)
        }
    }

    fun openAppInfo(app: AppInfo, request: LaunchRequest) {
        apps.openAppDetails(app.key, request)
    }

    fun addToHome(app: AppInfo) {
        viewModelScope.launch {
            val grid = settingsRepository.current().grid(screens.screenClass.value)
            val result = workspace.addAppToDesktop(app.key, grid.homeColumns, grid.homeRows)
            // an app added back to home is no longer one the user removed
            if (result is AddResult.Added && latestOverrides[app.key]?.homeRemoved == true) overrides.setHomeRemoved(app.key, false)
            events.send(DrawerEvent.AddedToHome(result))
        }
    }

    fun pinShortcut(shortcut: AppShortcut, owner: AppKey) {
        viewModelScope.launch {
            val grid = settingsRepository.current().grid(screens.screenClass.value)
            val result = shortcutPlacement.addToHome(shortcut, owner, grid.homeColumns, grid.homeRows)
            events.send(DrawerEvent.AddedToHome(result))
        }
    }

    fun setHidden(app: AppInfo, hidden: Boolean) {
        viewModelScope.launch { overrides.setHidden(app.key, hidden) }
    }

    /** drawer renames apply to the app everywhere, unlike renaming a single home icon */
    fun rename(app: AppInfo, label: String?) {
        viewModelScope.launch { overrides.setLabel(app.key, label) }
    }

    fun canUninstall(app: AppInfo): Boolean = apps.canUninstall(app.key)

    /** packs that are themselves hidden apps are left out, since the picker names each pack */
    suspend fun iconPacks(): List<IconPackInfo> {
        val hidden = latestOverrides.values.filter { it.hidden }.mapTo(HashSet()) { it.key.packageName }
        return iconPacks.installedPacks().filterNot { it.packageName in hidden }
    }

    /** change icon is offered only when it can lead somewhere: a pack to pick from, or an icon to reset */
    fun canChangeIcon(entry: DrawerEntry): Boolean = iconPacks.packs.value.isNotEmpty() || entry.customIcon

    suspend fun packIconNames(pack: String): List<String> = iconPacks.drawableNames(pack)

    fun setCustomIcon(app: AppInfo, icon: CustomIcon?) {
        viewModelScope.launch { overrides.setIcon(app.key, icon) }
    }

    fun hasWidgets(app: AppInfo): Boolean = widgetPackages.value.contains(app.key.packageName to app.key.userSerial)

    fun uninstall(app: AppInfo) {
        apps.requestUninstall(app.key)
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 64
    }
}

private fun AppInfo.toEntry(
    override: AppOverride?,
    installed: Map<AppKey, AppInfo>,
    overrides: Map<AppKey, AppOverride>,
    pinned: Map<ShortcutKey, AppShortcut>?,
) = DrawerEntry(
    app = this,
    hidden = override?.hidden == true,
    renamed = override?.customLabel != null,
    customIcon = override?.customIcon != null,
    swipeUp = resolveSwipe(override?.swipeUp, installed, overrides, pinned),
    swipeDown = resolveSwipe(override?.swipeDown, installed, overrides, pinned),
)

/**
 * hidden apps never show here, search included, so they cannot be found from the drawer. they come
 * back only through the hidden apps page in settings, which is behind authentication.
 */
internal data class ProfileLists(
    val personal: List<DrawerEntry>,
    val work: List<DrawerEntry>,
    val hasWorkProfile: Boolean,
)

/**
 * splits the drawer by profile. the work profile counts as present even when every work app is
 * hidden, so hiding apps never makes the tabs vanish from under the user. with tabs turned off
 * every app shares one list, as the drawer was before tabs existed.
 */
internal fun profileLists(sorted: List<DrawerEntry>, query: String, tabs: Boolean = true): ProfileLists {
    if (!tabs) return ProfileLists(personal = visibleEntries(sorted, query), work = emptyList(), hasWorkProfile = false)
    val (work, personal) = sorted.partition { it.app.isWorkProfile }
    return ProfileLists(
        personal = visibleEntries(personal, query),
        work = visibleEntries(work, query),
        hasWorkProfile = work.isNotEmpty(),
    )
}

internal fun visibleEntries(sorted: List<DrawerEntry>, query: String): List<DrawerEntry> {
    val shown = sorted.filterNot { it.hidden }
    if (query.isBlank()) return shown
    val byKey = shown.associateBy { it.app.key }
    return filterApps(shown.map { it.app }, query).mapNotNull { byKey[it.key] }
}
