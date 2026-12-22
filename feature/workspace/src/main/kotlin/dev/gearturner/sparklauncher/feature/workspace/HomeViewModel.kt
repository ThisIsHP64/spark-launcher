package dev.gearturner.sparklauncher.feature.workspace

import dev.gearturner.sparklauncher.core.ui.DragPayload
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.LaunchRequest
import dev.gearturner.sparklauncher.core.apps.LaunchResult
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
import dev.gearturner.sparklauncher.core.data.labelFor
import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.ProfileKind
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.hiddenPackageOwners
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.CellPlacement
import dev.gearturner.sparklauncher.core.model.Container
import dev.gearturner.sparklauncher.core.model.DropPlan
import dev.gearturner.sparklauncher.core.model.DropTarget
import dev.gearturner.sparklauncher.core.model.Dragged
import dev.gearturner.sparklauncher.core.model.GridProfile
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.ScreenClass
import dev.gearturner.sparklauncher.core.model.IconSource
import dev.gearturner.sparklauncher.core.model.ItemType
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.ShortcutKey
import dev.gearturner.sparklauncher.core.model.SwipeDirection
import dev.gearturner.sparklauncher.core.model.SwipeTarget
import dev.gearturner.sparklauncher.core.icons.IconPackInfo
import dev.gearturner.sparklauncher.core.icons.IconPackRepository
import dev.gearturner.sparklauncher.core.model.CustomIcon
import dev.gearturner.sparklauncher.core.model.Span
import dev.gearturner.sparklauncher.core.model.SUBGRID
import dev.gearturner.sparklauncher.core.model.WidgetOptions
import dev.gearturner.sparklauncher.core.model.WorkspaceItem
import dev.gearturner.sparklauncher.core.ui.ShortcutChoices
import dev.gearturner.sparklauncher.core.ui.SwipeChoice
import dev.gearturner.sparklauncher.core.ui.resolveSwipe
import dev.gearturner.sparklauncher.core.ui.splitShortcuts
import dev.gearturner.sparklauncher.feature.widgets.WidgetBinder
import dev.gearturner.sparklauncher.feature.widgets.WidgetHostManager
import dev.gearturner.sparklauncher.feature.widgets.WidgetProvider
import dev.gearturner.sparklauncher.feature.widgets.WidgetRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** anything that occupies cells on a home page or a dock slot */
sealed interface HomeTile {
    val itemId: Long
    val placement: CellPlacement
}

/** one tappable thing on home: an app, or a shortcut that belongs to [app] */
data class HomeCell(
    override val itemId: Long,
    val app: AppInfo,
    val title: String,
    override val placement: CellPlacement,
    val shortcut: ShortcutKey? = null,
    /** true when the user renamed this item, which offers a reset in the rename dialog */
    val renamed: Boolean = false,
    /** only app items have swipe actions, and a target that is gone is left out so the default swipe applies */
    val swipeUp: SwipeChoice? = null,
    val swipeDown: SwipeChoice? = null,
    /** its profile is paused, so it is drawn greyed out and a tap offers to unpause instead of launching */
    val paused: Boolean = false,
) : HomeTile {
    val iconSource: IconSource
        get() = shortcut?.let { IconSource.Shortcut(it, app.key) } ?: IconSource.App(app.key)
}

/** a hosted widget; [provider] is null when the providing app is gone or its profile is paused */
data class WidgetTile(
    override val itemId: Long,
    override val placement: CellPlacement,
    val appWidgetId: Int,
    val providerKey: AppKey,
    val options: WidgetOptions,
    val provider: WidgetProvider?,
) : HomeTile

data class FolderTile(
    override val itemId: Long,
    /** null until the user names it, so the ui can show a localized default */
    val name: String?,
    override val placement: CellPlacement,
    val children: List<HomeCell>,
    /** what a swipe on the folder opens, resolved like an app icon's so a target that is gone drops out */
    val swipeUp: SwipeChoice? = null,
    val swipeDown: SwipeChoice? = null,
) : HomeTile

data class HomeUiState(
    val loading: Boolean = true,
    val pages: List<List<HomeTile>> = listOf(emptyList()),
    val dock: List<HomeTile> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    /** the grid of the screen class home is on, which is what pages and the dock are laid out in */
    val grid: GridProfile = settings.grid(ScreenClass.COMPACT),
)

/** whether home still shows an item, on any page, in the dock, or inside a folder in either */
internal fun HomeUiState.shows(itemId: Long): Boolean = (pages.asSequence().flatten() + dock).any { tile ->
    tile.itemId == itemId || (tile is FolderTile && tile.children.any { it.itemId == itemId })
}

sealed interface HomeEvent {
    data class LaunchFailed(val label: String) : HomeEvent

    /** the system refused to unpause work, most often because spark is not the default home app */
    data object ProfileChangeFailed : HomeEvent
    data class ShortcutAdded(val result: AddResult) : HomeEvent
    data object DropRefused : HomeEvent

    /** a change to the layout was asked for while home is locked */
    data object HomeLocked : HomeEvent
    data object SwipeNotSaved : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val workspace: WorkspaceRepository,
    private val apps: AppsRepository,
    private val shortcuts: ShortcutsRepository,
    private val shortcutPlacement: ShortcutPlacement,
    private val overrides: AppOverridesRepository,
    private val settingsRepository: SettingsRepository,
    private val widgets: WidgetRepository,
    private val widgetHost: WidgetHostManager,
    private val iconPacks: IconPackRepository,
    private val screens: ScreenClassSource,
    private val profiles: ProfilesRepository,
) : ViewModel() {

    @Volatile
    private var latestOverrides: Map<AppKey, AppOverride> = emptyMap()


    private val events = Channel<HomeEvent>(Channel.BUFFERED)
    val oneShotEvents: Flow<HomeEvent> = events.receiveAsFlow()

    @Volatile
    private var latestItems: List<WorkspaceItem> = emptyList()

        private val decorations = combine(
        shortcuts.pinned,
        overrides.overrides.onEach { latestOverrides = it },
        widgets.providers,
        profiles.profiles,
    ) { pinned, appOverrides, providers, states ->
        Decorations(pinned, appOverrides, providers, states.pausedSerials())
    }

    val state: StateFlow<HomeUiState> = combine(
        workspace.items.onEach { latestItems = it },
        apps.apps,
        settingsRepository.settings,
        decorations,
        screens.screenClass,
    ) { items, installed, settings, (pinned, appOverrides, providers, paused), screenClass ->
        val grid = settings.grid(screenClass)
        if (installed == null) {
            HomeUiState(loading = true, settings = settings, grid = grid)
        } else {
            // without host access the pinned list reads empty, so placed shortcuts are trusted as is
            val pinnedOrNull = pinned.takeIf { shortcuts.hasHostPermission }
            buildState(items, installed, settings, pinnedOrNull, appOverrides, providers.associateBy { it.key }, grid, paused)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    init {
        viewModelScope.launch { applyDefaultLayoutOnce() }
    }

    /** locks or unlocks the home layout; read back from settings so every surface follows at once */
    fun setHomeLocked(locked: Boolean) {
        viewModelScope.launch { settingsRepository.update { it.copy(homeLocked = locked) } }
    }

    /** tells the user why a drag or edit did nothing, for a drag that starts on a locked home */
    fun reportLocked() {
        events.trySend(HomeEvent.HomeLocked)
    }

    /**
     * true when home is locked, after telling the user so. read from storage rather than the ui
     * state, which only updates while home is on screen, so a change from settings is never missed.
     */
    private suspend fun refusedWhileLocked(): Boolean {
        if (!settingsRepository.current().homeLocked) return false
        events.send(HomeEvent.HomeLocked)
        return true
    }

    /** unpauses the work profile from a paused app's prompt; home redraws once the system reports it */
    fun unpauseWork() {
        val work = profiles.profiles.value.ofKind(ProfileKind.WORK) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (profiles.setPaused(work.serial, false) is ProfileToggleResult.Failed) events.send(HomeEvent.ProfileChangeFailed)
        }
    }

    fun launch(cell: HomeCell, request: LaunchRequest) {
        val result = cell.shortcut?.let { shortcuts.launch(it, request) } ?: apps.launch(cell.app.key, request)
        if (result is LaunchResult.Failed) events.trySend(HomeEvent.LaunchFailed(cell.title))
    }

    fun launchSwipe(action: SwipeChoice, request: LaunchRequest) {
        val result = when (val target = action.target) {
            is SwipeTarget.App -> apps.launch(target.key, request)
            is SwipeTarget.Shortcut -> shortcuts.launch(target.key, request)
        }
        if (result is LaunchResult.Failed) events.trySend(HomeEvent.LaunchFailed(action.label))
    }

    /** apps a swipe can open, named the way the user sees them elsewhere; hidden and private apps are left out */
    fun swipeApps(): List<AppInfo> = apps.apps.value.orEmpty()
        .filter { it.canLeaveDrawer }
        .filterNot { latestOverrides[it.key]?.hidden == true }
        .map { it.copy(label = latestOverrides.labelFor(it.key, it.label)) }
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
            if (!shortcutPlacement.bindSwipe(owner, direction, target)) events.trySend(HomeEvent.SwipeNotSaved)
        }
    }

    /** a folder's swipes change what it does rather than where it is, so they stay open on a locked home */
    fun setFolderSwipe(folderId: Long, direction: SwipeDirection, target: SwipeTarget?) {
        viewModelScope.launch {
            if (!shortcutPlacement.bindFolderSwipe(folderId, direction, target)) events.trySend(HomeEvent.SwipeNotSaved)
        }
    }

    fun launchShortcut(shortcut: AppShortcut, request: LaunchRequest) {
        if (shortcuts.launch(shortcut.key, request) is LaunchResult.Failed) {
            events.trySend(HomeEvent.LaunchFailed(shortcut.shortLabel))
        }
    }

    fun openAppInfo(cell: HomeCell, request: LaunchRequest) {
        apps.openAppDetails(cell.app.key, request)
    }

    /** shortcut items have no shortcuts of their own, so their menu stays short */
    suspend fun menuShortcuts(cell: HomeCell): List<AppShortcut> =
        if (cell.shortcut != null) emptyList() else shortcuts.menuShortcuts(cell.app.key)

    fun pinShortcut(shortcut: AppShortcut, owner: AppKey) {
        viewModelScope.launch {
            if (refusedWhileLocked()) return@launch
            val grid = currentGrid()
            val result = shortcutPlacement.addToHome(shortcut, owner, grid.homeColumns, grid.homeRows)
            events.send(HomeEvent.ShortcutAdded(result))
        }
    }

    fun canUninstall(cell: HomeCell): Boolean = cell.shortcut == null && apps.canUninstall(cell.app.key)

    /** places a dragged app inside an open folder; a refused drop is reported like any other */
    fun dropIntoFolder(dragged: Dragged, folderId: Long, rank: Int, onSettled: () -> Unit) {
        viewModelScope.launch {
            try {
                if (refusedWhileLocked()) return@launch
                val placed = writeThenAwaitLayout { workspace.dropIntoFolder(dragged, folderId, rank) }
                if (placed) clearHomeRemoved(dragged) else events.send(HomeEvent.DropRefused)
            } finally {
                onSettled()
            }
        }
    }

    /** an app dragged back onto home is no longer removed, so reinstalling it later puts it back too */
    private suspend fun clearHomeRemoved(dragged: Dragged) {
        val key = (dragged as? Dragged.NewApp)?.key ?: return
        if (latestOverrides[key]?.homeRemoved == true) overrides.setHomeRemoved(key, false)
    }

    fun reorderInFolder(itemId: Long, toRank: Int) {
        viewModelScope.launch {
            if (refusedWhileLocked()) return@launch
            workspace.reorderInFolder(itemId, toRank)
        }
    }

    fun rename(itemId: Long, title: String?) {
        viewModelScope.launch { workspace.rename(itemId, title) }
    }

    /**
     * an app icon's name is the app's own, so the drawer, search and widget picker follow it. a null
     * title resets the app to its system name everywhere.
     */
    fun renameApp(cell: HomeCell, title: String?) {
        viewModelScope.launch { overrides.setLabel(cell.app.key, title) }
    }

    /**
     * in home only mode every app lives on home, so removing an app marks it removed instead; otherwise
     * it would be put straight back. unlike a hidden app it still answers search, where its menu can
     * add it to home again. [onSettled] runs once home no longer shows the item or the removal is
     * refused, so a dragged item never flashes at its old spot.
     */
    fun remove(itemId: Long, onSettled: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (refusedWhileLocked()) return@launch
                val item = latestItems.firstOrNull { it.id == itemId }
                val app = item?.app
                if (settingsRepository.current().homeMode == HomeMode.HOME_ONLY && item?.type == ItemType.APP && app != null) {
                    overrides.setHomeRemoved(app, true)
                }
                shortcutPlacement.removeFromHome(itemId)
                // waits for this item rather than the next layout, since marking the app removed publishes
                // one of its own while the item is still on home
                withTimeoutOrNull(SETTLE_TIMEOUT_MS) { state.first { !it.shows(itemId) } }
            } finally {
                onSettled()
            }
        }
    }

    fun canUninstall(key: AppKey): Boolean = apps.canUninstall(key)

    /**
     * only on home only mode apps: there the drawer is search only, so without this the one way to hide
     * an app is to find it in search first. drawer mode already has hide in the drawer menu.
     */
    fun canHide(cell: HomeCell): Boolean = cell.shortcut == null && state.value.settings.homeMode == HomeMode.HOME_ONLY

    /** hides first so the home only sync, which re-adds missing apps, never sees the app as missing */
    fun hide(cell: HomeCell) {
        viewModelScope.launch {
            overrides.setHidden(cell.app.key, true)
            shortcutPlacement.removeFromHome(cell.itemId)
        }
    }

    fun uninstall(key: AppKey) {
        apps.requestUninstall(key)
    }

    /**
     * writes a drop. [onSettled] runs once home shows the new layout or the drop is refused, which
     * is when the dragged icon's original spot can show again without flashing the old position.
     */
    fun drop(dragged: Dragged, target: DropTarget, onSettled: () -> Unit) {
        viewModelScope.launch {
            try {
                if (refusedWhileLocked()) return@launch
                val grid = currentGrid()
                val plan = writeThenAwaitLayout(changed = { it != DropPlan.Reject && it != DropPlan.NoChange }) {
                    workspace.drop(dragged, target, grid.homeColumns, grid.homeRows, grid.dockSlots)
                }
                if (plan == DropPlan.Reject) events.send(HomeEvent.DropRefused) else clearHomeRemoved(dragged)
            } finally {
                onSettled()
            }
        }
    }

    /**
     * runs [write], then, when [changed] says it moved something, waits for home to publish the
     * layout it produced. the database reports a write a few frames before that layout reaches the
     * screen, so settling any sooner briefly reveals the dragged item at its old spot. the wait is
     * capped so a slow or skipped update can never leave the item hidden.
     */
    private suspend fun <T> writeThenAwaitLayout(changed: (T) -> Boolean = { it == true }, write: suspend () -> T): T =
        coroutineScope {
            // subscribed before the write, so an update that lands while it runs is still caught
            val nextLayout = async(start = CoroutineStart.UNDISPATCHED) { state.drop(1).first() }
            try {
                val result = write()
                if (changed(result)) withTimeoutOrNull(SETTLE_TIMEOUT_MS) { nextLayout.await() }
                result
            } finally {
                nextLayout.cancel()
            }
        }

    /** looks the dragged item up by id; the repository re-reads it inside the transaction anyway */
    fun existing(itemId: Long): WorkspaceItem? = latestItems.firstOrNull { it.id == itemId }

    /**
     * moves a home item one whole cell, or to the same spot on a neighbouring page, for people who
     * cannot drag, such as talkback users. unlike a drop it never makes or joins a folder: a spot
     * that is taken, or off the grid, is refused with the usual message.
     */
    fun moveBy(itemId: Long, dx: Int, dy: Int, dPage: Int) {
        viewModelScope.launch {
            if (refusedWhileLocked()) return@launch
            val item = existing(itemId)?.takeIf { it.container == Container.Desktop } ?: return@launch
            val p = item.placement
            val page = p.page + dPage
            if (page < 0) {
                events.send(HomeEvent.DropRefused)
                return@launch
            }
            val target = DropTarget.Desktop(page, p.cellX + dx * SUBGRID, p.cellY + dy * SUBGRID)
            val grid = currentGrid()
            val dragged = Dragged.Existing(item)
            val plan = workspace.previewDrop(dragged, target, grid.homeColumns, grid.homeRows, grid.dockSlots)
            if (plan !is DropPlan.Place) {
                events.send(HomeEvent.DropRefused)
                return@launch
            }
            workspace.drop(dragged, target, grid.homeColumns, grid.homeRows, grid.dockSlots)
        }
    }

    /** whether a drag carries one app or shortcut, the only things that can join a folder */
    fun isSingleIcon(payload: DragPayload): Boolean = when (payload) {
        is DragPayload.NewApp -> true
        is DragPayload.NewWidget -> false
        is DragPayload.Existing -> existing(payload.itemId)?.type.let { it == ItemType.APP || it == ItemType.SHORTCUT }
    }

    /** spark becoming the default home app is the moment shortcut access appears */
    fun onResume() {
        shortcuts.refresh()
        widgets.refresh()
    }

    /** packs that are themselves hidden apps are left out, since the picker names each pack */
    suspend fun iconPacks(): List<IconPackInfo> {
        val hidden = latestOverrides.values.filter { it.hidden }.mapTo(HashSet()) { it.key.packageName }
        return iconPacks.installedPacks().filterNot { it.packageName in hidden }
    }

    suspend fun packIconNames(pack: String): List<String> = iconPacks.drawableNames(pack)

    fun hasCustomIcon(key: AppKey): Boolean = latestOverrides[key]?.customIcon != null

    /** change icon is offered only when it can lead somewhere: a pack to pick from, or an icon to reset */
    fun canChangeIcon(key: AppKey): Boolean = iconPacks.packs.value.isNotEmpty() || hasCustomIcon(key)

    /** null restores the app's own icon, or the selected pack's */
    fun setCustomIcon(key: AppKey, icon: CustomIcon?) {
        viewModelScope.launch { overrides.setIcon(key, icon) }
    }

    fun hasWidgets(packageName: String): Boolean = widgets.providers.value.any { it.key.packageName == packageName }

    /**
     * places a widget from the picker. the spot is checked before the system is asked to bind, so
     * the user never grants access or fills in a setup screen for a widget that cannot land.
     * [span] is in half cells, like every home placement.
     */
    fun placeWidget(providerKey: AppKey, span: Span, target: DropTarget, binder: WidgetBinder?, onSettled: () -> Unit) {
        viewModelScope.launch {
            try {
                if (refusedWhileLocked()) return@launch
                val provider = widgets.provider(providerKey)
                val grid = currentGrid()
                val probe = Dragged.NewWidget(providerKey, NO_WIDGET_ID, span)
                val fits = workspace.previewDrop(probe, target, grid.homeColumns, grid.homeRows, grid.dockSlots)
                if (provider == null || binder == null || fits !is DropPlan.Place) {
                    events.send(HomeEvent.DropRefused)
                    return@launch
                }
                val appWidgetId = binder.bindAndConfigure(provider.info, provider.needsConfiguration) ?: return@launch
                val placed = workspace.drop(
                    Dragged.NewWidget(providerKey, appWidgetId, span),
                    target,
                    grid.homeColumns,
                    grid.homeRows,
                    grid.dockSlots,
                )
                // the spot can fill up while a setup screen is open; the bound widget is then released
                if (placed !is DropPlan.Place) {
                    widgetHost.delete(appWidgetId)
                    events.send(HomeEvent.DropRefused)
                }
            } finally {
                onSettled()
            }
        }
    }

    /** tapping a widget in the picker puts it in the first spot it fits; [cells] is its size in whole cells */
    fun addWidget(providerKey: AppKey, cells: Span, binder: WidgetBinder?) {
        viewModelScope.launch {
            if (refusedWhileLocked()) return@launch
            val grid = currentGrid()
            val span = Span(cells.x * SUBGRID, cells.y * SUBGRID)
            val spot = workspace.firstFreeDesktopSpot(span.x, span.y, grid.homeColumns, grid.homeRows)
            if (spot == null) {
                events.send(HomeEvent.ShortcutAdded(AddResult.NoSpace))
                return@launch
            }
            placeWidget(providerKey, span, DropTarget.Desktop(spot.page, spot.cellX, spot.cellY), binder) {}
        }
    }

    fun resizeWidget(itemId: Long, placement: CellPlacement) {
        viewModelScope.launch {
            if (refusedWhileLocked()) return@launch
            val grid = currentGrid()
            if (!workspace.resize(itemId, placement, grid.homeColumns, grid.homeRows)) {
                events.send(HomeEvent.DropRefused)
            }
        }
    }

    fun updateWidgetOptions(itemId: Long, options: WidgetOptions) {
        viewModelScope.launch { workspace.updateWidgetOptions(itemId, options) }
    }

    fun reconfigureWidget(appWidgetId: Int, binder: WidgetBinder?) {
        binder ?: return
        viewModelScope.launch { binder.reconfigure(appWidgetId) }
    }

    private suspend fun applyDefaultLayoutOnce() {
        if (settingsRepository.current().defaultLayoutApplied) return
        if (workspace.isEmpty()) {
            workspace.seedDock(apps.defaultDockApps().take(currentGrid().dockSlots))
        }
        settingsRepository.update { it.copy(defaultLayoutApplied = true) }
    }

    /** the grid of the screen home is on right now, which every placement is checked against */
    private suspend fun currentGrid(): GridProfile = settingsRepository.current().grid(screens.screenClass.value)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L

        /** the longest a drop waits for home to show its new layout; the lifted copy covers this wait */
        const val SETTLE_TIMEOUT_MS = 350L

        // a placeholder for checking whether a spot fits before any id is allocated
        const val NO_WIDGET_ID = 0
    }
}

/**
 * joins stored items with installed apps and shortcuts. items whose app or shortcut is missing are
 * hidden rather than deleted, because apps on adopted storage or in a paused profile come back later.
 * [pinned] is null when shortcut state is unknown, in which case shortcut items are shown as stored.
 */
internal fun buildState(
    items: List<WorkspaceItem>,
    installed: List<AppInfo>,
    settings: LauncherSettings,
    pinned: Map<ShortcutKey, AppShortcut>? = null,
    appOverrides: Map<AppKey, AppOverride> = emptyMap(),
    widgetProviders: Map<AppKey, WidgetProvider> = emptyMap(),
    grid: GridProfile = settings.grid(ScreenClass.COMPACT),
    pausedSerials: Set<Long> = emptySet(),
): HomeUiState {
    val byKey: Map<AppKey, AppInfo> = installed.associateBy { it.key }
    fun WorkspaceItem.toCell(): HomeCell? {
        // private apps never show on home, even if one was stored there before it moved into the space
        val installedInfo = app?.let(byKey::get)?.takeIf { it.canLeaveDrawer } ?: return null
        val paused = installedInfo.key.userSerial in pausedSerials
        val appLabel = appOverrides.labelFor(installedInfo.key, installedInfo.label)
        // the cell carries the app under the name the user gave it, so menus and dialogs show that name
        val info = installedInfo.copy(label = appLabel)
        return when (type) {
            ItemType.APP -> {
                val override = appOverrides[info.key]
                // the app's own name always wins, so a rename made anywhere reads the same here
                HomeCell(
                    id, info, appLabel, placement,
                    renamed = override?.customLabel != null,
                    // a swipe target that is gone resolves to null, which hands the swipe back to home
                    swipeUp = resolveSwipe(override?.swipeUp, byKey, appOverrides, pinned),
                    swipeDown = resolveSwipe(override?.swipeDown, byKey, appOverrides, pinned),
                    paused = paused,
                )
            }
            ItemType.SHORTCUT -> {
                val key = shortcutKey ?: return null
                val live = pinned?.let { it[key] ?: return null }
                // a shortcut's stored title is its label from when it was placed, so it is not a rename
                val title = customTitle ?: live?.shortLabel ?: appLabel
                HomeCell(id, info, title, placement, shortcut = key, renamed = live != null && customTitle != live.shortLabel, paused = paused)
            }
            ItemType.FOLDER, ItemType.WIDGET -> null
        }
    }
    fun WorkspaceItem.toTile(): HomeTile? {
        if (type == ItemType.WIDGET) {
            val key = app ?: return null
            val widgetId = appWidgetId ?: return null
            // a widget keeps its cells even while unavailable, and shows a placeholder there
            return WidgetTile(id, placement, widgetId, key, widgetOptions, widgetProviders[key])
        }
        if (type != ItemType.FOLDER) return toCell()
        val children = items.filter { it.container == Container.Folder(id) }
            .sortedBy { it.placement.cellX }
            .mapNotNull { it.toCell() }
        // a folder whose apps are all unavailable has nothing to show or open
        if (children.isEmpty()) return null
        return FolderTile(
            id,
            customTitle,
            placement,
            children,
            swipeUp = resolveSwipe(swipeUp, byKey, appOverrides, pinned),
            swipeDown = resolveSwipe(swipeDown, byKey, appOverrides, pinned),
        )
    }
    val desktop = items.filter { it.container == Container.Desktop }
        // placements are in half cells, so the grid is measured in those too
        .filter { it.placement.cellX < grid.homeColumns * SUBGRID && it.placement.cellY < grid.homeRows * SUBGRID }
        .mapNotNull { it.toTile() }
    val pageCount = (desktop.maxOfOrNull { it.placement.page } ?: 0) + 1
    val pages = List(pageCount) { page -> desktop.filter { it.placement.page == page } }
    val dock = items.filter { it.container == Container.Dock && it.placement.cellX < grid.dockSlots }
        .mapNotNull { it.toTile() }
        .sortedBy { it.placement.cellX }
    return HomeUiState(loading = false, pages = pages, dock = dock, settings = settings, grid = grid)
}

/** what home draws on top of the stored layout, kept together so the main combine stays within five sources */
private data class Decorations(
    val pinned: Map<ShortcutKey, AppShortcut>,
    val overrides: Map<AppKey, AppOverride>,
    val providers: List<WidgetProvider>,
    val pausedSerials: Set<Long>,
)
