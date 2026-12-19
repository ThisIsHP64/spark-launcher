package dev.gearturner.sparklauncher.feature.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.LaunchRequest
import dev.gearturner.sparklauncher.core.apps.LaunchResult
import dev.gearturner.sparklauncher.core.apps.ProfileState
import dev.gearturner.sparklauncher.core.apps.ProfileToggleResult
import dev.gearturner.sparklauncher.core.apps.ProfilesRepository
import dev.gearturner.sparklauncher.core.apps.ofKind
import dev.gearturner.sparklauncher.core.apps.pausedSerials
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
import dev.gearturner.sparklauncher.core.model.ProfileKind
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
import kotlinx.coroutines.flow.distinctUntilChanged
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
    /** its profile is paused, so it is drawn greyed out and a tap offers to unpause instead of launching */
    val paused: Boolean = false,
)

/** the drawer's profile tabs, in the order they are shown and paged */
enum class DrawerTab { PERSONAL, WORK, PRIVATE }

data class DrawerUiState(
    val query: String = "",
    /** every visible app when there is no work profile, otherwise only the personal ones */
    val entries: List<DrawerEntry> = emptyList(),
    val workEntries: List<DrawerEntry> = emptyList(),
    /** empty while private space is locked, since nothing private is loaded then */
    val privateEntries: List<DrawerEntry> = emptyList(),
    /** the tabs shown, in order; a single tab means the plain drawer, as on a phone with no other profile */
    val tabs: List<DrawerTab> = listOf(DrawerTab.PERSONAL),
    val workProfile: ProfileState? = null,
    val privateProfile: ProfileState? = null,
    val tab: DrawerTab = DrawerTab.PERSONAL,
    val settings: LauncherSettings = LauncherSettings(),
    val results: SearchResults = SearchResults(),
    /** columns of the screen class the drawer is on, since each class keeps its own grid */
    val columns: Int = settings.drawerColumns,
    /** the search the web row shows: turned on, a query typed, and some app there to take it */
    val webSearch: Boolean = false,
) {
    val hasTabs: Boolean get() = tabs.size > 1

    val workPaused: Boolean get() = workProfile?.paused == true

    val privateLocked: Boolean get() = privateProfile?.paused == true

    /** with tabs turned off the work apps switch leads the merged list, so pausing work never needs a tab */
    val workSwitchOnPersonal: Boolean get() = workProfile != null && DrawerTab.WORK !in tabs

    /**
     * private space hidden while locked has no tab, so searching for it by name is the only way back in,
     * as the system asks of launchers
     */
    val privateSpaceFindable: Boolean get() = privateProfile != null && DrawerTab.PRIVATE !in tabs

    /** a tab left selected after its profile goes away falls back to the personal list */
    fun entriesFor(tab: DrawerTab): List<DrawerEntry> = when {
        tab !in tabs -> entries
        tab == DrawerTab.WORK -> workEntries
        tab == DrawerTab.PRIVATE -> privateEntries
        else -> entries
    }

    /** search stays inside the selected tab, since a work app looks just like its personal twin */
    val shownEntries: List<DrawerEntry> get() = entriesFor(tab)

    /** what the keyboard's go key opens, and so what the drawer highlights */
    val topHit: TopHit? get() = if (query.isBlank()) null else topHitOf(shownEntries, results, query.trim().takeIf { webSearch })
}

/** the single result enter opens: the best app, or when no app matches, the first other result */
sealed interface TopHit {
    data class App(val entry: DrawerEntry) : TopHit
    data class Shortcut(val hit: ShortcutHit) : TopHit
    data class Contact(val hit: ContactHit) : TopHit
    data class Setting(val hit: SettingHit) : TopHit
    data class Web(val query: String) : TopHit
}

/**
 * follows the order the sections are drawn in, so the highlighted row is always the first one shown.
 * [webQuery] is set when the web row shows; it comes last, so enter only leaves spark when nothing here matched.
 */
internal fun topHitOf(entries: List<DrawerEntry>, results: SearchResults, webQuery: String? = null): TopHit? =
    entries.firstOrNull()?.let(TopHit::App)
        ?: results.shortcuts.firstOrNull()?.let(TopHit::Shortcut)
        ?: results.contacts.firstOrNull()?.let(TopHit::Contact)
        ?: results.settings.firstOrNull()?.let(TopHit::Setting)
        ?: webQuery?.let(TopHit::Web)

sealed interface DrawerEvent {
    data class LaunchFailed(val label: String) : DrawerEvent
    data object SwipeNotSaved : DrawerEvent
    data class AddedToHome(val result: AddResult) : DrawerEvent

    /** the system refused a pause, unpause, lock, or unlock, most often because spark is not the default home app */
    data object ProfileChangeFailed : DrawerEvent

    /** a private space screen could not be opened */
    data object PrivateSpaceUnavailable : DrawerEvent

    /** no app took the web search after all, such as one uninstalled since typing began */
    data object WebSearchFailed : DrawerEvent

    /** something was to be added to home while its layout is locked */
    data object HomeLocked : DrawerEvent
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
    private val profiles: ProfilesRepository,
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

    // checked once each time typing starts rather than per key, since an app that takes it rarely comes or goes mid search
    private val webAvailable = query.map { it.isNotBlank() }
        .distinctUntilChanged()
        .map { typing -> typing && search.canSearchWeb() }
        .flowOn(Dispatchers.IO)

    private val queryAndTab = combine(query, tab, webAvailable, ::Triple)

    private val entriesAndProfiles = combine(sortedEntries, profiles.profiles, ::Pair)

    val state: StateFlow<DrawerUiState> = combine(entriesAndProfiles, queryAndTab, settingsRepository.settings, results, screens.screenClass) { (sorted, states), (q, t, web), s, r, screenClass ->
        val work = states.ofKind(ProfileKind.WORK)
        val private = states.ofKind(ProfileKind.PRIVATE)
        val lists = profileLists(
            markPaused(sorted, states.pausedSerials()),
            q,
            tabs = s.drawerProfileTabs,
            hasWorkProfile = work != null,
            privateSpace = private,
        )
        // results trail the query by a short debounce; stale ones are dropped rather than shown for the wrong text
        DrawerUiState(
            query = q,
            entries = lists.personal,
            workEntries = lists.work,
            privateEntries = lists.private,
            tabs = lists.tabs,
            workProfile = work,
            privateProfile = private,
            tab = t,
            settings = s,
            results = if (r.query == q) r else SearchResults(),
            columns = s.grid(screenClass).drawerColumns,
            webSearch = web && s.searchWeb && q.isNotBlank(),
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

    /** pauses or unpauses the work profile; the drawer redraws once the system reports the change */
    fun setWorkPaused(paused: Boolean) {
        val work = state.value.workProfile ?: return
        toggle(work.serial, paused)
    }

    /** locking takes effect at once; unlocking hands off to the system's own credential prompt */
    fun setPrivateLocked(locked: Boolean) {
        val private = state.value.privateProfile ?: return
        toggle(private.serial, locked)
    }

    private fun toggle(serial: Long, paused: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (profiles.setPaused(serial, paused) is ProfileToggleResult.Failed) events.send(DrawerEvent.ProfileChangeFailed)
        }
    }

    val hasPrivateSpaceSettings: Boolean get() = profiles.hasPrivateSpaceSettings

    fun openPrivateSpaceSettings() {
        if (!profiles.openPrivateSpaceSettings()) events.trySend(DrawerEvent.PrivateSpaceUnavailable)
    }

    fun installPrivateApps() {
        if (!profiles.openPrivateSpaceInstall()) events.trySend(DrawerEvent.PrivateSpaceUnavailable)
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
            is TopHit.Web -> searchWeb(hit.query)
        }
    }

    fun searchWeb(query: String) {
        if (!search.searchWeb(query)) events.trySend(DrawerEvent.WebSearchFailed)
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

    /** every app a swipe can open except hidden and private ones, named the way the drawer shows them */
    fun swipeApps(): List<AppInfo> = apps.apps.value.orEmpty()
        .filter { it.canLeaveDrawer }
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
        if (!app.canLeaveDrawer) return
        viewModelScope.launch {
            if (refusedWhileHomeLocked()) return@launch
            val grid = settingsRepository.current().grid(screens.screenClass.value)
            val result = workspace.addAppToDesktop(app.key, grid.homeColumns, grid.homeRows)
            // an app added back to home is no longer one the user removed
            if (result is AddResult.Added && latestOverrides[app.key]?.homeRemoved == true) overrides.setHomeRemoved(app.key, false)
            events.send(DrawerEvent.AddedToHome(result))
        }
    }

    fun pinShortcut(shortcut: AppShortcut, owner: AppInfo) {
        if (!owner.canLeaveDrawer) return
        viewModelScope.launch {
            if (refusedWhileHomeLocked()) return@launch
            val grid = settingsRepository.current().grid(screens.screenClass.value)
            val result = shortcutPlacement.addToHome(shortcut, owner.key, grid.homeColumns, grid.homeRows)
            events.send(DrawerEvent.AddedToHome(result))
        }
    }

    // read from storage so a lock set a moment ago on home is honoured here too
    private suspend fun refusedWhileHomeLocked(): Boolean {
        if (!settingsRepository.current().homeLocked) return false
        events.send(DrawerEvent.HomeLocked)
        return true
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
    val private: List<DrawerEntry> = emptyList(),
    val tabs: List<DrawerTab> = if (hasWorkProfile) listOf(DrawerTab.PERSONAL, DrawerTab.WORK) else listOf(DrawerTab.PERSONAL),
)

/**
 * splits the drawer by profile. the work profile counts as present even when every work app is
 * hidden, so hiding apps never makes the tabs vanish from under the user. with tabs turned off
 * every work app shares the personal list, as the drawer was before tabs existed. private space
 * always keeps its own tab, since that tab is the only place to lock and unlock it, unless the
 * user asked the system to hide it while it is locked.
 */
internal fun profileLists(
    sorted: List<DrawerEntry>,
    query: String,
    tabs: Boolean = true,
    hasWorkProfile: Boolean = false,
    privateSpace: ProfileState? = null,
): ProfileLists {
    val (private, rest) = sorted.partition { it.app.isPrivateProfile }
    val privateTab = privateSpace != null && !(privateSpace.paused && privateSpace.hiddenWhileLocked)
    // a locked space lists nothing, and one without a tab must not leak its apps into the others
    val privateShown = if (privateTab && !privateSpace.paused) visibleEntries(private, query) else emptyList()
    if (!tabs) {
        return ProfileLists(
            personal = visibleEntries(rest, query),
            work = emptyList(),
            hasWorkProfile = false,
            private = privateShown,
            tabs = listOfNotNull(DrawerTab.PERSONAL, DrawerTab.PRIVATE.takeIf { privateTab }),
        )
    }
    val (work, personal) = rest.partition { it.app.isWorkProfile }
    val workTab = hasWorkProfile || work.isNotEmpty()
    return ProfileLists(
        personal = visibleEntries(personal, query),
        work = visibleEntries(work, query),
        hasWorkProfile = workTab,
        private = privateShown,
        tabs = listOfNotNull(DrawerTab.PERSONAL, DrawerTab.WORK.takeIf { workTab }, DrawerTab.PRIVATE.takeIf { privateTab }),
    )
}

/** greys out apps of a paused profile; a locked private space has no apps loaded to mark */
internal fun markPaused(sorted: List<DrawerEntry>, pausedSerials: Set<Long>): List<DrawerEntry> =
    if (pausedSerials.isEmpty()) sorted else sorted.map { if (it.app.key.userSerial in pausedSerials) it.copy(paused = true) else it }

internal fun visibleEntries(sorted: List<DrawerEntry>, query: String): List<DrawerEntry> {
    val shown = sorted.filterNot { it.hidden }
    if (query.isBlank()) return shown
    val byKey = shown.associateBy { it.app.key }
    return filterApps(shown.map { it.app }, query).mapNotNull { byKey[it.key] }
}
