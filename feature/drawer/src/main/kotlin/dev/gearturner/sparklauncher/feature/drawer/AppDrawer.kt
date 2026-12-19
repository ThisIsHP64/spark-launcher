package dev.gearturner.sparklauncher.feature.drawer

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

import dev.gearturner.sparklauncher.core.design.SparkSymbols
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import dev.gearturner.sparklauncher.core.design.SparkSearchFieldHeight
import dev.gearturner.sparklauncher.core.design.SparkSearchField
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import dev.gearturner.sparklauncher.core.apps.dotKey
import dev.gearturner.sparklauncher.core.ui.LocalNotificationDots

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import dev.gearturner.sparklauncher.core.ui.LargeSheetMaxWidth
import dev.gearturner.sparklauncher.core.ui.rememberScreenCorners
import dev.gearturner.sparklauncher.core.ui.sheetTopShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.data.AddResult
import dev.gearturner.sparklauncher.core.ui.LocalDrawer
import dev.gearturner.sparklauncher.core.ui.LocalWidgetPicker
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.IconSource
import androidx.compose.ui.geometry.Rect
import dev.gearturner.sparklauncher.core.ui.AppIcon
import dev.gearturner.sparklauncher.core.ui.DragController
import dev.gearturner.sparklauncher.core.ui.DragOrigin
import dev.gearturner.sparklauncher.core.ui.DragPayload
import dev.gearturner.sparklauncher.core.ui.DragSession
import dev.gearturner.sparklauncher.core.ui.IconDragHandler
import dev.gearturner.sparklauncher.core.ui.LocalDragController
import dev.gearturner.sparklauncher.core.ui.IconPickerDialog
import dev.gearturner.sparklauncher.core.ui.ItemMenu
import dev.gearturner.sparklauncher.core.ui.LaunchAnchor
import dev.gearturner.sparklauncher.core.ui.MenuAction
import dev.gearturner.sparklauncher.core.ui.MenuGroup
import dev.gearturner.sparklauncher.core.ui.DismissOnStop
import dev.gearturner.sparklauncher.core.ui.RenameDialog
import dev.gearturner.sparklauncher.core.ui.UnpauseWorkDialog
import dev.gearturner.sparklauncher.core.ui.SwipeActionsDialog
import dev.gearturner.sparklauncher.core.ui.BaseIconSize
import dev.gearturner.sparklauncher.core.ui.TilePadding
import dev.gearturner.sparklauncher.core.ui.DrawerController
import dev.gearturner.sparklauncher.core.ui.LabelStyle
import dev.gearturner.sparklauncher.core.ui.rememberLaunchAnchor


/** one inset for the top and sides so the search bar sits evenly inside the sheet */
private val SearchBarInset = LauncherTokens.DrawerInset
internal val DrawerCellPadding = 8.dp

// the drawer's notes under the search bar sit further in than the bar so they read as text, not a control
private val NoteSideInset = 32.dp


// app cells take this from the sheet's edge and center their icons in what is left
internal val DrawerGridSidePadding = 8.dp

/**
 * full width rows sit in the same grid, so they add the rest of the drawer inset themselves and line
 * up with the search bar and profile tabs above them
 */
internal val DrawerRowSideInset = LauncherTokens.DrawerInset - DrawerGridSidePadding

// a label filling its cell on an edge column then ends on the drawer inset, in line with the bars above
private val DrawerLabelInset = DrawerRowSideInset - TilePadding
private val ProfileToggleHeight = 48.dp

// separate rounded rectangles with one fixed shape, like the quick settings tiles, so only color marks the selection
private val ProfileToggleGap = 8.dp
private val ProfileToggleIconSize = 18.dp

// concentric with the pill shaped search bar, so the band around it reads as uniform at the corners too
private val DrawerCornerRadius = SparkSearchFieldHeight / 2 + SearchBarInset

@Composable
fun AppDrawer(
    viewModel: DrawerViewModel,
    drawer: DrawerController,
    blurBehind: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val personalGrid = rememberLazyGridState()
    val workGrid = rememberLazyGridState()
    val privateGrid = rememberLazyGridState()
    val pagerState = rememberPagerState { state.tabs.size }
    val tabs by rememberUpdatedState(state.tabs)
    // set by the search result that unlocks a hidden private space, so its tab is brought into view once it appears
    var revealPrivate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // the field owns its text so typing never waits on the view model, which kept resetting the cursor
    val searchState = rememberTextFieldState()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val resources = LocalResources.current

    BackHandler(enabled = drawer.isOpen) { drawer.close() }
    val dragController = LocalDragController.current
    // an app dragged out of the drawer is still owned by its grid cell, so the drawer must stay composed
    val draggingFromDrawer = dragController?.session?.origin == DragOrigin.Drawer

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collect(viewModel::onQueryChange)
    }
    // the page in view decides which profile search and the go key work on, whether reached by tap or swipe
    LaunchedEffect(pagerState) {
        snapshotFlow { tabs.getOrElse(pagerState.currentPage) { DrawerTab.PERSONAL } }.collect(viewModel::selectTab)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { revealPrivate && DrawerTab.PRIVATE in tabs }.collect { ready ->
            if (ready) {
                revealPrivate = false
                searchState.clearText()
                pagerState.animateScrollToPage(tabs.indexOf(DrawerTab.PRIVATE))
            }
        }
    }
    // the highlighted top hit is what the go key opens, so it has to stay in view as the query changes.
    // requests rather than suspending scrolls, since a page never shown has no layout to wait for
    LaunchedEffect(state.query) {
        if (state.query.isNotBlank()) {
            personalGrid.requestScrollToItem(0)
            workGrid.requestScrollToItem(0)
            privateGrid.requestScrollToItem(0)
        }
    }
    // an app lifted out of search results heads for home, so the keyboard must not cover the dock
    // and bottom rows it may land on. the search text itself is still cleared once the drawer closes
    LaunchedEffect(draggingFromDrawer) {
        if (draggingFromDrawer) {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }
    // a fully closed drawer resets so the next open starts at the top with an empty search
    LaunchedEffect(drawer, dragController) {
        snapshotFlow { drawer.value == 0f && dragController?.session == null }.collect { closed ->
            if (closed) {
                // a search request that never reached a fully open drawer must not linger to the next open
                drawer.consumeSearchRequest()
                keyboard?.hide()
                focusManager.clearFocus()
                searchState.clearText()
                personalGrid.requestScrollToItem(0)
                workGrid.requestScrollToItem(0)
                privateGrid.requestScrollToItem(0)
                pagerState.requestScrollToPage(0)
                revealPrivate = false
                viewModel.selectTab(DrawerTab.PERSONAL)
            }
        }
    }
    LaunchedEffect(viewModel, resources) {
        viewModel.oneShotEvents.collect { event ->
            val message = when (event) {
                is DrawerEvent.LaunchFailed -> resources.getString(R.string.drawer_launch_failed, event.label)
                DrawerEvent.SwipeNotSaved -> resources.getString(R.string.drawer_swipe_not_saved)
                is DrawerEvent.AddedToHome -> resources.getString(
                    when (event.result) {
                        is AddResult.Added -> R.string.drawer_added
                        AddResult.AlreadyOnHome -> R.string.drawer_already_added
                        AddResult.NoSpace -> R.string.drawer_no_space
                    },
                )
                DrawerEvent.ProfileChangeFailed -> resources.getString(R.string.drawer_profile_change_failed)
                DrawerEvent.PrivateSpaceUnavailable -> resources.getString(R.string.drawer_private_unavailable)
                DrawerEvent.HomeLocked -> resources.getString(R.string.drawer_home_locked)
                DrawerEvent.WebSearchFailed -> resources.getString(R.string.drawer_web_search_failed)
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // in home only mode every app is already on home, so swiping up is just a search
    val searchOnly = state.settings.homeMode == HomeMode.HOME_ONLY
    val searchFocus = remember { FocusRequester() }
    // the keyboard comes up once the sheet has fully arrived, in search only mode or when a
    // gesture asked for search rather than the app list
    LaunchedEffect(drawer, searchOnly) {
        snapshotFlow { drawer.value == 1f && (searchOnly || drawer.searchRequested) }.collect { focus ->
            if (focus) {
                drawer.consumeSearchRequest()
                searchFocus.requestFocus()
            }
        }
    }

    if (!drawer.isVisible && !draggingFromDrawer) return

    val closeOnOverscroll = remember(drawer) { DrawerNestedScroll(drawer) }
    val headerDrag = rememberDraggableState { delta -> drawer.dragBy(-delta) }
    val statusBars = WindowInsets.statusBars
    val screenCorners = rememberScreenCorners()
    val drawerCornerPx = with(LocalDensity.current) { DrawerCornerRadius.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // past the cap the sheet no longer reaches the screen's corners, so it keeps its own rounding
        val narrow = maxWidth > LargeSheetMaxWidth
        if (narrow && !draggingFromDrawer) {
            // the home screen beside a narrow sheet stays out of reach while it is open: a tap there
            // closes the drawer, and a drag there moves it like a drag on the search bar does
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(drawer) { detectTapGestures { drawer.close() } }
                    .draggable(
                        state = headerDrag,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity -> drawer.settle(-velocity) },
                    ),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                // a narrow sheet floats over home rather than replacing it, so it stops below the status
                // bar instead of running up behind the clock and icons
                .then(if (narrow) Modifier.windowInsetsPadding(statusBars.only(WindowInsetsSides.Top)) else Modifier)
                .widthIn(max = LargeSheetMaxWidth)
                .fillMaxSize()
                .graphicsLayer {
                    translationY = (1f - drawer.value) * size.height
                    alpha = (drawer.value * LauncherTokens.DrawerOpenFade).coerceAtMost(1f)
                    shape = sheetTopShape(narrow, drawerCornerPx, screenCorners, translationY)
                    clip = true
                }
                .nestedScroll(closeOnOverscroll),
        ) {
            // a surface swallows touches, so home icons below never react. its content color does not
            // reach the column beside it, which takes the launcher's default instead. it is a see through tint over the blurred wallpaper, like the notification shade, and
            // solid when the system is not blurring anything behind it
            Surface(color = LauncherTokens.drawerSheetColor(blurBehind), modifier = Modifier.fillMaxSize()) {}
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // a narrow sheet already sits below the status bar, so it needs no clearance of its own
                    .then(if (narrow) Modifier else Modifier.statusBarClearance(drawer, statusBars)),
            ) {
                // pressing enter opens the top result, the fastest way to launch anything by name
                SparkSearchField(
                    state = searchState,
                    placeholder = stringResource(R.string.drawer_search_hint),
                    onSubmit = { state.topHit?.let(viewModel::open) },
                    modifier = Modifier
                        .draggable(
                            state = headerDrag,
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity -> drawer.settle(-velocity) },
                        )
                        // nothing below the bar: the tabs and the grid each keep the drawer gap above themselves
                        .padding(start = SearchBarInset, top = SearchBarInset, end = SearchBarInset)
                        .focusRequester(searchFocus),
                )
                if (searchOnly && state.query.isBlank()) {
                    Text(
                        text = stringResource(R.string.drawer_search_only_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = NoteSideInset, top = LauncherTokens.DrawerGap, end = NoteSideInset),
                    )
                }
                if (state.shownEntries.isEmpty() && state.results.isEmpty && !state.webSearch && state.query.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.drawer_no_results, state.query),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = NoteSideInset, top = LauncherTokens.DrawerGap, end = NoteSideInset),
                    )
                }
                if (state.hasTabs) {
                    ProfileTabs(
                        tabs = state.tabs,
                        pagerState = pagerState,
                        onSelect = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                    )
                    // the pager only claims sideways drags, so vertical scrolls still reach the drawer's close gesture
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val tab = state.tabs.getOrElse(page) { DrawerTab.PERSONAL }
                        DrawerGrid(
                            tab = tab,
                            entries = state.entriesFor(tab),
                            state = state,
                            gridState = when (tab) {
                                DrawerTab.PERSONAL -> personalGrid
                                DrawerTab.WORK -> workGrid
                                DrawerTab.PRIVATE -> privateGrid
                            },
                            searchOnly = searchOnly,
                            viewModel = viewModel,
                            drawer = drawer,
                            onRevealPrivate = { revealPrivate = true },
                        )
                    }
                } else {
                    DrawerGrid(
                        tab = DrawerTab.PERSONAL,
                        entries = state.entries,
                        state = state,
                        gridState = personalGrid,
                        searchOnly = searchOnly,
                        viewModel = viewModel,
                        drawer = drawer,
                        onRevealPrivate = { revealPrivate = true },
                    )
                }
            }
        }
    }
}

/**
 * the highlight's span in tile units, from its start edge to its end edge, at a pager position from 0
 * to [count] - 1. between two tabs the leading edge crosses during the first half of a swipe and the
 * trailing edge during the second, so halfway through the highlight spans both tiles before settling.
 */
internal fun highlightSpan(progress: Float, count: Int): Pair<Float, Float> {
    if (count < 2) return 0f to 1f
    val p = progress.coerceIn(0f, (count - 1).toFloat())
    val from = floor(p).toInt().coerceAtMost(count - 2)
    val f = p - from
    val start = from + (f * 2f - 1f).coerceIn(0f, 1f)
    val end = from + 1 + (f * 2f).coerceIn(0f, 1f)
    return start to end
}

/** how much of tile [index] a highlight spanning [span] covers, from 0 to 1 */
internal fun tileCoverage(span: Pair<Float, Float>, index: Int): Float =
    (min(span.second, index + 1f) - max(span.first, index.toFloat())).coerceIn(0f, 1f)

/** how much of each of two tiles the highlight covers at a pager position from 0 (personal) to 1 (work) */
internal fun profileHighlight(progress: Float): Pair<Float, Float> {
    val span = highlightSpan(progress, 2)
    return tileCoverage(span, 0) to tileCoverage(span, 1)
}

@Composable
private fun ProfileTabs(tabs: List<DrawerTab>, pagerState: PagerState, onSelect: (Int) -> Unit) {
    // read lazily so dragging redraws the highlight without recomposing the drawer every frame
    val progress = { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    // theme roles rather than fixed colors, so the toggle follows the wallpaper like the rest of the system
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val tileShape = MaterialTheme.shapes.large
    val count = tabs.size
    Row(
        horizontalArrangement = Arrangement.spacedBy(ProfileToggleGap),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SearchBarInset, top = LauncherTokens.DrawerGap, end = SearchBarInset)
            .height(ProfileToggleHeight)
            .selectableGroup()
            .drawBehind {
                val gap = ProfileToggleGap.toPx()
                val corner = CornerRadius(tileShape.topStart.toPx(size, this))
                val tile = (size.width - gap * (count - 1)) / count
                val (spanStart, spanEnd) = highlightSpan(progress(), count)
                // an edge moving across one tile also crosses the gap after it, so edges step by tile plus gap.
                // they are worked out left to right, then mirrored so the highlight follows the row in rtl
                val start = spanStart * (tile + gap)
                val end = spanEnd * (tile + gap) - gap
                val rtl = layoutDirection == LayoutDirection.Rtl
                fun x(left: Float, right: Float) = if (rtl) size.width - right else left
                for (i in 0 until count) {
                    drawRoundRect(track, Offset(x(i * (tile + gap), i * (tile + gap) + tile), 0f), Size(tile, size.height), corner)
                }
                drawRoundRect(highlight, Offset(x(start, end), 0f), Size(end - start, size.height), corner)
            },
    ) {
        tabs.forEachIndexed { index, tab ->
            val (label, icon) = when (tab) {
                DrawerTab.PERSONAL -> R.string.drawer_tab_personal to SparkSymbols.Person
                DrawerTab.WORK -> R.string.drawer_tab_work to SparkSymbols.Work
                DrawerTab.PRIVATE -> R.string.drawer_tab_private to SparkSymbols.Lock
            }
            ProfileTile(
                label = stringResource(label),
                icon = icon,
                selected = pagerState.currentPage == index,
                coverage = { tileCoverage(highlightSpan(progress(), count), index) },
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProfileTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    coverage: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // text follows the highlight across the tile so it never sits light on light or dark on dark mid swipe
    val content = lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.onPrimaryContainer,
        coverage(),
    )
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.large)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(ProfileToggleIconSize))
        Spacer(Modifier.width(8.dp))
        Text(label, color = content, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun DrawerGrid(
    tab: DrawerTab,
    entries: List<DrawerEntry>,
    state: DrawerUiState,
    gridState: LazyGridState,
    searchOnly: Boolean,
    viewModel: DrawerViewModel,
    drawer: DrawerController,
    onRevealPrivate: () -> Unit,
) {
    val privateSpaceName = stringResource(R.string.drawer_private_space)
    // private apps are never on home, so in home only mode their tab is the one place they are listed
    val shown = if (searchOnly && state.query.isBlank() && tab != DrawerTab.PRIVATE) emptyList() else entries
    val appStart = remember { AppStart() }
    // the scroller only serves the alphabetical list, so a search or a short list goes without it
    val browsing = state.query.isBlank() && state.settings.drawerFastScroller
    val sections = remember(shown, browsing) { if (browsing) fastScrollSections(shown.map { it.app.label }) else emptyList() }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(state.columns),
            state = gridState,
            contentPadding = PaddingValues(
                start = DrawerGridSidePadding,
                end = DrawerGridSidePadding,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            val topHit = state.topHit
            // spaces every piece below the bar or tabs the same visible gap apart
            val rhythm = DrawerRhythm()
            appStart.index = leadingItems(tab, state, viewModel, privateSpaceName, hasApps = shown.isNotEmpty(), rhythm, onRevealPrivate)
            items(shown, key = { entry -> entry.app.key.toString() }) { entry ->
                DrawerItem(
                    entry = entry,
                    // matched by key so the other page, seen mid swipe, never highlights its own first app
                    topHit = topHit is TopHit.App && topHit.entry.app.key == entry.app.key,
                    iconScale = state.settings.iconScale,
                    showLabels = state.settings.showDrawerLabels,
                    homeLocked = state.settings.homeLocked,
                    viewModel = viewModel,
                    drawer = drawer,
                )
            }
            searchSections(state.results, topHit, state.query.trim().takeIf { state.webSearch }, viewModel, rhythm)
        }
        if (sections.size >= MIN_FAST_SCROLL_SECTIONS) {
            DrawerFastScroller(
                sections = sections,
                gridState = gridState,
                appStart = appStart,
                modifier = Modifier.padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            )
        }
    }
}

// one letter is no index at all
private const val MIN_FAST_SCROLL_SECTIONS = 2

/**
 * everything a tab shows above its apps: the calculator, the profile's own rows, and the private space
 * hit. returns how many grid items it added, which is where the first app lands.
 */
private fun LazyGridScope.leadingItems(
    tab: DrawerTab,
    state: DrawerUiState,
    viewModel: DrawerViewModel,
    privateSpaceName: String,
    hasApps: Boolean,
    rhythm: DrawerRhythm,
    onRevealPrivate: () -> Unit,
): Int {
    var added = 0
    state.results.calculation?.let {
        added += with(rhythm) { rows("calc") }
        added += calculatorRow(state.query.trim(), it)
    }
    // the profile's own controls lead its tab while browsing, and step aside for a search
    if (state.query.isBlank()) {
        when (tab) {
            DrawerTab.WORK -> {
                added += with(rhythm) { rows("work") }
                added += workPauseRow(state.workPaused, viewModel::setWorkPaused)
            }
            DrawerTab.PRIVATE -> if (state.privateLocked) {
                added += with(rhythm) { piece("private_locked", top = 0.dp, bottom = 0.dp) }
                added += privateSpaceLocked { viewModel.setPrivateLocked(false) }
            } else {
                added += with(rhythm) { rows("private") }
                added += privateSpaceRows(
                    hasSettings = viewModel.hasPrivateSpaceSettings,
                    onLock = { viewModel.setPrivateLocked(true) },
                    onSettings = viewModel::openPrivateSpaceSettings,
                    onInstall = viewModel::installPrivateApps,
                )
            }
            DrawerTab.PERSONAL -> Unit
        }
    }
    if (tab == DrawerTab.PERSONAL && state.privateSpaceFindable && namesPrivateSpace(state.query, privateSpaceName)) {
        added += with(rhythm) { rows("private_hit") }
        added += privateSpaceHit {
            onRevealPrivate()
            viewModel.setPrivateLocked(false)
        }
    }
    if (hasApps) added += with(rhythm) { icons("apps") }
    return added
}

/**
 * pads the content only by the part of the status bar the drawer's top edge has actually reached,
 * so mid swipe the search bar sits right under the rounded edge instead of below an empty band.
 * this runs in the layout phase, so dragging relayouts without recomposing the grid every frame.
 */
private fun Modifier.statusBarClearance(drawer: DrawerController, statusBars: WindowInsets): Modifier =
    layout { measurable, constraints ->
        val height = constraints.maxHeight
        val drawerTop = ((1f - drawer.value) * height).toInt()
        val clearance = (statusBars.getTop(this) - drawerTop).coerceAtLeast(0)
        val placeable = measurable.measure(
            constraints.copy(
                minHeight = (constraints.minHeight - clearance).coerceAtLeast(0),
                maxHeight = (height - clearance).coerceAtLeast(0),
            ),
        )
        layout(placeable.width, placeable.height + clearance) { placeable.place(0, clearance) }
    }

@Composable
private fun DrawerItem(
    entry: DrawerEntry,
    topHit: Boolean,
    iconScale: Float,
    showLabels: Boolean,
    homeLocked: Boolean,
    viewModel: DrawerViewModel,
    drawer: DrawerController,
) {
    val app = entry.app
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var changingIcon by remember { mutableStateOf(false) }
    var editingSwipes by remember { mutableStateOf(false) }
    var askingUnpause by remember { mutableStateOf(false) }
    DismissOnStop {
        menuOpen = false
        renaming = false
        changingIcon = false
        editingSwipes = false
        askingUnpause = false
    }
    val anchor = rememberLaunchAnchor()
    val actions = drawerItemActions(
        entry, viewModel, anchor, homeLocked,
        onRename = { renaming = true },
        onChangeIcon = { changingIcon = true },
        onSwipeActions = { editingSwipes = true },
    )
    val dragController = LocalDragController.current
    val canUninstall = viewModel.canUninstall(app)
    // a locked home takes nothing new, so there is nowhere to drag an app to
    val canPlace = app.canLeaveDrawer && !homeLocked
    val dragHandler = remember(dragController, app.key, canUninstall, drawer, app.label, canPlace) {
        // a private app cannot be placed anywhere, so there is nothing to drag it to
        dragController?.takeIf { canPlace }?.let { controller ->
            drawerDragHandler(controller, drawer, anchor, DragPayload.NewApp(app.key, canUninstall), app.label) { menuOpen = false }
        }
    }
    Box(
        modifier = Modifier.padding(vertical = DrawerCellPadding),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            source = IconSource.App(app.key),
            label = app.label,
            iconSize = BaseIconSize * iconScale,
            labelStyle = if (showLabels || topHit) LabelStyle.OnSurface else LabelStyle.Hidden,
            anchor = anchor,
            onClick = { if (entry.paused) askingUnpause = true else viewModel.launch(app, anchor.request()) },
            onLongClick = { menuOpen = true },
            dragHandler = dragHandler,
            showDot = app.key.dotKey in LocalNotificationDots.current,
            paused = entry.paused,
            // a halo in the icon's shape marks what the keyboard's go key opens
            highlighted = topHit,
            labelInset = DrawerLabelInset,
        )
        ItemMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            iconBounds = anchor::boundsInRoot,
            owner = app.key,
            loadShortcuts = { viewModel.menuShortcuts(app) },
            onShortcutClick = { viewModel.launchShortcut(it, anchor.request()) },
            onPinShortcut = if (canPlace) { shortcut -> viewModel.pinShortcut(shortcut, app) } else null,
            actions = actions,
        )
    }
    if (askingUnpause) {
        UnpauseWorkDialog(
            onConfirm = {
                askingUnpause = false
                viewModel.setWorkPaused(false)
            },
            onDismiss = { askingUnpause = false },
        )
    }
    if (renaming) {
        RenameDialog(
            currentName = app.label,
            canReset = entry.renamed,
            onConfirm = { label ->
                renaming = false
                viewModel.rename(app, label)
            },
            onDismiss = { renaming = false },
        )
    }
    if (editingSwipes) {
        SwipeActionsDialog(
            appLabel = app.label,
            up = entry.swipeUp,
            down = entry.swipeDown,
            apps = remember { viewModel.swipeApps() },
            hasShortcutAccess = viewModel.hasShortcutAccess,
            loadShortcuts = viewModel::swipeShortcuts,
            onSet = { direction, target -> viewModel.setSwipe(app.key, direction, target) },
            onDismiss = { editingSwipes = false },
        )
    }
    if (changingIcon) {
        IconPickerDialog(
            appLabel = app.label,
            hasCustomIcon = entry.customIcon,
            loadPacks = viewModel::iconPacks,
            loadNames = viewModel::packIconNames,
            onPick = {
                changingIcon = false
                viewModel.setCustomIcon(app, it)
            },
            onReset = {
                changingIcon = false
                viewModel.setCustomIcon(app, null)
            },
            onDismiss = { changingIcon = false },
        )
    }
}

@Composable
private fun drawerItemActions(
    entry: DrawerEntry,
    viewModel: DrawerViewModel,
    anchor: LaunchAnchor,
    homeLocked: Boolean,
    onRename: () -> Unit,
    onChangeIcon: () -> Unit,
    onSwipeActions: () -> Unit,
): List<MenuAction> {
    val app = entry.app
    val swipeActions = stringResource(R.string.drawer_swipe_actions)
    val changeIcon = stringResource(R.string.drawer_change_icon)
    val addToHome = stringResource(R.string.drawer_add_to_home)
    val appInfo = stringResource(R.string.drawer_app_info)
    val rename = stringResource(R.string.drawer_rename)
    val hide = stringResource(R.string.drawer_hide)
    val uninstall = stringResource(R.string.drawer_uninstall)
    val widgets = stringResource(R.string.drawer_widgets)
    val picker = LocalWidgetPicker.current
    val drawer = LocalDrawer.current
    return buildList {
        // a private app stays in its tab, so nothing here may place it or its widgets elsewhere
        val placeable = app.canLeaveDrawer
        // a locked home keeps its layout, so adding an app or a widget to it waits until it is unlocked
        if (placeable && !homeLocked) add(MenuAction(addToHome, SparkSymbols.AddHome) { viewModel.addToHome(app) })
        if (placeable && !homeLocked && picker != null && viewModel.hasWidgets(app)) {
            add(
                MenuAction(widgets, SparkSymbols.Widgets) {
                    drawer?.close()
                    picker.open(app.key.packageName)
                },
            )
        }
        add(MenuAction(appInfo, SparkSymbols.Info) { viewModel.openAppInfo(app, anchor.request()) })
        add(MenuAction(rename, SparkSymbols.Edit, onClick = onRename))
        if (viewModel.canChangeIcon(entry)) add(MenuAction(changeIcon, SparkSymbols.Image, onClick = onChangeIcon))
        if (placeable) add(MenuAction(swipeActions, SparkSymbols.SwipeVertical, onClick = onSwipeActions))
        // the hidden apps page leaves private apps out, so one hidden here could never be restored
        if (placeable) add(MenuAction(hide, SparkSymbols.VisibilityOff) { viewModel.setHidden(app, true) })
        if (viewModel.canUninstall(app)) {
            add(MenuAction(uninstall, SparkSymbols.Delete, MenuGroup.Destructive) { viewModel.uninstall(app) })
        }
    }
}


/** dragging an app out closes the drawer so the home screen is there to drop it on, as on pixel */
private fun drawerDragHandler(
    controller: DragController,
    drawer: DrawerController,
    anchor: LaunchAnchor,
    payload: DragPayload,
    label: String,
    closeMenu: () -> Unit,
): IconDragHandler = object : IconDragHandler {
    override fun onDragStart(fingerInRoot: Offset, iconBoundsInRoot: Rect) {
        closeMenu()
        drawer.close()
        controller.start(
            DragSession(
                payload = payload,
                origin = DragOrigin.Drawer,
                icon = anchor.icon,
                sizePx = iconBoundsInRoot.size,
                grabOffset = fingerInRoot - iconBoundsInRoot.topLeft,
                fingerInRoot = fingerInRoot,
                label = label,
            ),
        )
    }

    override fun onDragMove(fingerInRoot: Offset) = controller.move(fingerInRoot)

    override fun onDragEnd() = controller.drop {}

    override fun onDragCancel() = controller.cancel()
}

/**
 * lets the grid hand leftover scroll to the drawer: pulling down past the top closes it,
 * and while partly closed, scrolling up reopens it before the grid moves.
 */
private class DrawerNestedScroll(private val drawer: DrawerController) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && drawer.value < 1f && available.y < 0f) {
            drawer.dragBy(-available.y)
            return Offset(0f, available.y)
        }
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
            drawer.dragBy(-available.y)
            return Offset(0f, available.y)
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (drawer.value < 1f) {
            drawer.settle(-available.y)
            return available
        }
        return Velocity.Zero
    }
}
