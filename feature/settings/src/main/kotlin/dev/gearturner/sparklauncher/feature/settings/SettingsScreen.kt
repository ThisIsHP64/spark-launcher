package dev.gearturner.sparklauncher.feature.settings

import dev.gearturner.sparklauncher.core.design.SparkSymbols
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material3.ListItemShapes
import dev.gearturner.sparklauncher.core.design.Choice
import dev.gearturner.sparklauncher.core.design.SparkTokens
import dev.gearturner.sparklauncher.core.design.SparkGroup
import dev.gearturner.sparklauncher.core.design.panel
import dev.gearturner.sparklauncher.core.design.SparkGroupScope
import dev.gearturner.sparklauncher.core.design.link
import dev.gearturner.sparklauncher.core.design.info
import dev.gearturner.sparklauncher.core.design.toggle
import dev.gearturner.sparklauncher.core.design.choices
import dev.gearturner.sparklauncher.core.design.RowModifier
import dev.gearturner.sparklauncher.core.design.RowAlignment
import dev.gearturner.sparklauncher.core.design.groupRowColors
import dev.gearturner.sparklauncher.core.design.SparkChoiceDialog
import dev.gearturner.sparklauncher.core.design.SparkSectionHeader
import dev.gearturner.sparklauncher.core.design.SparkFooter
import dev.gearturner.sparklauncher.core.design.SparkEmptyNote
import dev.gearturner.sparklauncher.core.design.SectionHue
import dev.gearturner.sparklauncher.core.design.SparkSectionIcon
import dev.gearturner.sparklauncher.core.design.SparkTopBar
import androidx.compose.material3.SegmentedListItem
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import dev.gearturner.sparklauncher.core.model.AppKey
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import dev.gearturner.sparklauncher.core.model.GridLimits
import dev.gearturner.sparklauncher.core.model.HomeMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.model.ColorSource
import dev.gearturner.sparklauncher.core.model.IconShape
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.PaletteStyleOption
import dev.gearturner.sparklauncher.core.model.ScreenClass
import dev.gearturner.sparklauncher.core.model.ThemeMode
import dev.gearturner.sparklauncher.core.ui.BaseIconSize
import dev.gearturner.sparklauncher.core.ui.LocalIconStyle
import dev.gearturner.sparklauncher.core.ui.rememberAppIcon
import dev.gearturner.sparklauncher.core.ui.rememberIconShape
import kotlin.math.roundToInt

/** hand picked accents that each produce a pleasant palette in every style */
private val SwatchColors = listOf(
    0xFF4A6FA5, 0xFF3E7CB1, 0xFF00796B, 0xFF2E7D32, 0xFF7CB342, 0xFFF9A825,
    0xFFEF6C00, 0xFFD84315, 0xFFC2185B, 0xFF8E24AA, 0xFF5E35B1, 0xFF6D4C41,
).map { it.toInt() }

private enum class SettingsPage { MAIN, LOOK, HOME, DRAWER, HIDDEN_APPS, PINNED_SHORTCUTS, GESTURES, SEARCH, ABOUT, LIBRARIES, LICENSE }

/** a short list of sections, each its own page, so no single page grows into a wall of options */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsScreen(settings: LauncherSettings, viewModel: SettingsViewModel) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var license by rememberSaveable { mutableStateOf(LicenseKind.GPL3) }
    val parent = page.parent(license)
    val openLicense: (LicenseKind) -> Unit = {
        license = it
        page = SettingsPage.LICENSE
    }
    BackHandler(enabled = parent != null) { parent?.let { page = it } }
    val hiddenApps by viewModel.hiddenApps.collectAsStateWithLifecycle()
    val unlocked by viewModel.hiddenUnlocked.collectAsStateWithLifecycle()
    val pinnedShortcuts by viewModel.pinnedShortcuts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    // one host for every page, so a message survives the page sliding away under it
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message -> scope.launch { snackbars.showSnackbar(message) } }
    LaunchedEffect(viewModel, resources) {
        viewModel.unpinFailed.collect { snackbars.showSnackbar(resources.getString(R.string.settings_pinned_unpin_failed)) }
    }
    val lock = remember(context) { HiddenAppsLock(context) }
    DisposableEffect(lock) { onDispose(lock::cancel) }
    // every entry to the hidden apps page asks again; being unlocked only vets a page restored from saved state
    val openHidden: () -> Unit = {
        lock.authenticate(
            title = resources.getString(R.string.settings_hidden_apps_lock_title),
            subtitle = resources.getString(R.string.settings_hidden_apps_lock_subtitle),
        ) { result ->
            when (result) {
                LockResult.Granted -> {
                    viewModel.unlockHidden()
                    page = SettingsPage.HIDDEN_APPS
                }
                LockResult.Unavailable -> notify(resources.getString(R.string.settings_hidden_apps_lock_unavailable))
                LockResult.Failed -> notify(resources.getString(R.string.settings_hidden_apps_lock_failed))
                LockResult.Cancelled -> Unit
            }
        }
    }
    // a page restored after the process died or settings was backgrounded has not passed the lock
    LaunchedEffect(unlocked, page) {
        if (!unlocked && page == SettingsPage.HIDDEN_APPS) page = SettingsPage.MAIN
    }
    // the list names hidden apps, so keep it out of screenshots and the recents thumbnail
    val showingHidden = page == SettingsPage.HIDDEN_APPS
    DisposableEffect(showingHidden, context) {
        val window = context.findActivity()?.window
        if (showingHidden) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    // only the main list outlives its page, so coming back keeps its scroll position
    val mainListState = rememberLazyListState()
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        // the fading pages are partly see through, so the themed background sits under them
        // instead of the white window behind the activity
        modifier = Modifier.background(SparkTokens.PageColor),
        targetState = page,
        transitionSpec = {
            // deeper pages enter from the end and shallower ones from the start
            val direction = if (targetState.depth(license) >= initialState.depth(license)) 1 else -1
            val enter = slideInHorizontally(motion.defaultSpatialSpec()) { direction * it / 4 } +
                fadeIn(motion.defaultEffectsSpec())
            val exit = slideOutHorizontally(motion.defaultSpatialSpec()) { -direction * it / 4 } +
                fadeOut(motion.fastEffectsSpec())
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = "settings page",
    ) { shown ->
        // each page owns its bar state and list state, so a page always opens at the top and expanded
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        val listState = if (shown == SettingsPage.MAIN) mainListState else rememberLazyListState()
        val shownParent = shown.parent(license)
        val licenseParagraphs = if (shown == SettingsPage.LICENSE) rememberLicenseParagraphs(license) else emptyList()
        Scaffold(
            // a step below the rows, so the groups stand off the page
            containerColor = SparkTokens.PageColor,
            // with no bar to measure, the collapse limit is never set and the behavior would swallow
            // every upward scroll trying to collapse it, freezing the list wherever it overflows
            modifier = if (shown != SettingsPage.MAIN) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier,
            // the main page opens on spark's centered branding in the list itself, so it has no bar
            topBar = {
                if (shown != SettingsPage.MAIN) {
                    // the main page leaves with the system back gesture; only sub-pages show a way up
                    SparkTopBar(
                        title = title(shown, license),
                        backDescription = stringResource(R.string.settings_back),
                        onBack = shownParent?.let { up -> { page = up } },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbars) },
        ) { padding ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // rows stretched across a tablet are hard to read, so wide screens center them at a capped
                // width; the margins stay part of the list, so a scroll that starts there still scrolls
                val sideMargin = ((maxWidth - SettingsMaxWidth) / 2).coerceAtLeast(0.dp)
                val layoutDirection = LocalLayoutDirection.current
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(layoutDirection) + sideMargin,
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(layoutDirection) + sideMargin,
                        bottom = padding.calculateBottomPadding(),
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                ) {
                    when (shown) {
                        SettingsPage.MAIN -> mainPage(open = { page = it }, onOpenHidden = openHidden)
                        SettingsPage.LOOK -> lookPage(settings, viewModel)
                        SettingsPage.HOME -> homePage(settings, viewModel, pinnedShortcuts?.size) { page = SettingsPage.PINNED_SHORTCUTS }
                        SettingsPage.DRAWER -> drawerPage(settings, viewModel)
                        SettingsPage.HIDDEN_APPS -> hiddenAppsPage(hiddenApps.takeIf { unlocked }, settings.homeMode, viewModel::unhide)
                        SettingsPage.PINNED_SHORTCUTS -> pinnedShortcutsPage(pinnedShortcuts, viewModel.hasShortcutAccess, viewModel::deleteShortcut)
                        SettingsPage.GESTURES -> gesturesPage(settings, viewModel)
                        SettingsPage.SEARCH -> searchPage(settings, viewModel)
                        SettingsPage.ABOUT -> aboutPage(onOpenLicense = openLicense, onOpenLibraries = { page = SettingsPage.LIBRARIES }, notify = notify)
                        SettingsPage.LIBRARIES -> librariesPage(openLicense)
                        SettingsPage.LICENSE -> licenseTextPage(licenseParagraphs)
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/** the widest the settings list grows; past this, lines get too long to read comfortably */
private val SettingsMaxWidth = 720.dp

/** how many steps from the main page, which decides the slide direction */
private fun SettingsPage.depth(license: LicenseKind): Int = when (this) {
    SettingsPage.MAIN -> 0
    SettingsPage.LIBRARIES, SettingsPage.PINNED_SHORTCUTS -> 2
    SettingsPage.LICENSE -> if (license == LicenseKind.GPL3) 2 else 3
    else -> 1
}

/** each page goes back to the page that opened it; spark's own license opens from about */
private fun SettingsPage.parent(license: LicenseKind): SettingsPage? = when (this) {
    SettingsPage.MAIN -> null
    SettingsPage.LIBRARIES -> SettingsPage.ABOUT
    SettingsPage.PINNED_SHORTCUTS -> SettingsPage.HOME
    SettingsPage.LICENSE -> if (license == LicenseKind.GPL3) SettingsPage.ABOUT else SettingsPage.LIBRARIES
    else -> SettingsPage.MAIN
}

@Composable
private fun title(page: SettingsPage, license: LicenseKind): String = when (page) {
    SettingsPage.MAIN -> stringResource(R.string.settings_title)
    SettingsPage.LOOK -> stringResource(R.string.settings_page_look)
    SettingsPage.HOME -> stringResource(R.string.settings_page_home)
    SettingsPage.DRAWER -> stringResource(R.string.settings_page_drawer)
    SettingsPage.HIDDEN_APPS -> stringResource(R.string.settings_hidden_apps)
    SettingsPage.PINNED_SHORTCUTS -> stringResource(R.string.settings_pinned_shortcuts)
    SettingsPage.GESTURES -> stringResource(R.string.settings_page_gestures)
    SettingsPage.SEARCH -> stringResource(R.string.settings_page_search)
    SettingsPage.ABOUT -> stringResource(R.string.settings_page_about)
    SettingsPage.LIBRARIES -> stringResource(R.string.settings_about_libraries)
    SettingsPage.LICENSE -> stringResource(license.title)
}

private fun LazyListScope.mainPage(open: (SettingsPage) -> Unit, onOpenHidden: () -> Unit) {
    item { BrandHeader(showDetails = false) }
    item {
        SparkGroup {
            // filled glyphs on circles, as pixel settings leads its top level; the hue is used only
            // when the language gives each section its own
            section(R.string.settings_page_look, R.string.settings_page_look_summary, SparkSymbols.Palette, SectionHue.Orange) {
                open(SettingsPage.LOOK)
            }
            section(R.string.settings_page_home, R.string.settings_page_home_summary, SparkSymbols.GridView, SectionHue.Blue) {
                open(SettingsPage.HOME)
            }
            section(R.string.settings_page_drawer, R.string.settings_page_drawer_summary, SparkSymbols.Apps, SectionHue.Blue) {
                open(SettingsPage.DRAWER)
            }
            // asks for the lock before opening; no count, since even how many apps are hidden is
            // something the lock keeps private
            section(R.string.settings_hidden_apps, R.string.settings_hidden_apps_summary, SparkSymbols.VisibilityOffFilled, SectionHue.Blue, onClick = onOpenHidden)
            section(R.string.settings_page_gestures, R.string.settings_page_gestures_summary, SparkSymbols.Gesture, SectionHue.Pink) {
                open(SettingsPage.GESTURES)
            }
            section(R.string.settings_page_search, R.string.settings_page_search_summary, SparkSymbols.Search, SectionHue.Cyan) {
                open(SettingsPage.SEARCH)
            }
            section(R.string.settings_page_about, R.string.settings_page_about_summary, SparkSymbols.InfoFilled, SectionHue.Cyan) {
                open(SettingsPage.ABOUT)
            }
        }
    }
}

/** a top level row that opens one section page */
// lowercase like the design module's row builders it sits beside
@Suppress("ComposableNaming")
@Composable
private fun SparkGroupScope.section(
    @StringRes title: Int,
    @StringRes summary: Int,
    icon: ImageVector,
    hue: SectionHue,
    onClick: () -> Unit,
) = link(stringResource(title), stringResource(summary), key = title, leading = { SparkSectionIcon(icon, hue) }, onClick = onClick)

private fun LazyListScope.lookPage(settings: LauncherSettings, viewModel: SettingsViewModel) {
    item { SparkSectionHeader(stringResource(R.string.settings_theme)) }
    item {
        SparkGroup {
            choices(
                options = listOf(
                    Choice(ThemeMode.SYSTEM, stringResource(R.string.settings_theme_system)),
                    Choice(ThemeMode.LIGHT, stringResource(R.string.settings_theme_light)),
                    Choice(ThemeMode.DARK, stringResource(R.string.settings_theme_dark)),
                ),
                selected = settings.themeMode,
            ) { mode -> viewModel.update { it.copy(themeMode = mode) } }
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_section_colors)) }
    // the preview leads the colors so every control below visibly changes it
    item { SparkGroup { panel { PalettePreview() } } }

    item { SparkSectionHeader(stringResource(R.string.settings_color_source)) }
    item {
        SparkGroup {
            choices(
                options = listOf(
                    Choice(ColorSource.WALLPAPER, stringResource(R.string.settings_color_wallpaper)),
                    Choice(ColorSource.CUSTOM, stringResource(R.string.settings_color_custom)),
                ),
                selected = settings.colorSource,
            ) { source -> viewModel.update { it.copy(colorSource = source) } }
        }
    }
    // one list item that is always present and animates its own content, so the rows below slide
    // instead of the list renumbering its items as the picker comes and goes
    item {
        AnimatedVisibility(visible = settings.colorSource == ColorSource.CUSTOM) {
            Column {
                SparkSectionHeader(stringResource(R.string.settings_custom_color))
                SparkGroup {
                    panel {
                        SeedColorPicker(
                            selected = settings.seedColor,
                            onSelect = { color -> viewModel.update { it.copy(seedColor = color) } },
                            onPreview = viewModel::previewSeed,
                            onCommit = viewModel::commitSeed,
                        )
                    }
                }
            }
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_palette_style)) }
    item {
        SparkGroup {
            choices(
                options = listOf(
                    Choice(PaletteStyleOption.TONAL_SPOT, stringResource(R.string.settings_style_tonal_spot)),
                    Choice(PaletteStyleOption.VIBRANT, stringResource(R.string.settings_style_vibrant)),
                    Choice(PaletteStyleOption.EXPRESSIVE, stringResource(R.string.settings_style_expressive)),
                    Choice(PaletteStyleOption.FIDELITY, stringResource(R.string.settings_style_fidelity)),
                    Choice(PaletteStyleOption.MONOCHROME, stringResource(R.string.settings_style_monochrome)),
                ),
                selected = settings.paletteStyle,
            ) { style -> viewModel.update { it.copy(paletteStyle = style) } }
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_section_icons)) }
    item {
        SparkGroup {
            panel { IconPreviewRow(viewModel) }
            panel {
                IconShapeRow(settings.iconShape) { shape -> viewModel.update { it.copy(iconShape = shape) } }
                AnimatedVisibility(visible = settings.iconShape == IconShape.ROUNDED) {
                    Column {
                        CornerSlider(settings.iconCornerRadiusPercent) { percent ->
                            viewModel.update { it.copy(iconCornerRadiusPercent = percent) }
                        }
                    }
                }
            }
            iconPackLink(settings.iconPack, viewModel)
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_section_icon_colors)) }
    item {
        SparkGroup {
            toggle(
                title = stringResource(R.string.settings_themed_icons),
                summary = stringResource(R.string.settings_themed_icons_summary),
                checked = settings.themedIcons,
            ) { on -> viewModel.update { it.copy(themedIcons = on) } }
            // directly under themed icons and disabled without them, since it only applies to them
            toggle(
                title = stringResource(R.string.settings_themed_fallback),
                summary = stringResource(R.string.settings_themed_fallback_summary),
                checked = settings.themedIconFallback,
                enabled = settings.themedIcons,
            ) { on -> viewModel.update { it.copy(themedIconFallback = on) } }
        }
    }
}

private fun LazyListScope.homePage(
    settings: LauncherSettings,
    viewModel: SettingsViewModel,
    pinnedCount: Int?,
    onOpenPinned: () -> Unit,
) {
    item { SparkSectionHeader(stringResource(R.string.settings_section_layout)) }
    item {
        SparkGroup {
            // each layout explains itself in its own row, so the choice is made knowing what it does
            choices(
                options = listOf(
                    Choice(HomeMode.DRAWER, stringResource(R.string.settings_home_mode_drawer), stringResource(R.string.settings_home_mode_drawer_summary)),
                    Choice(
                        HomeMode.HOME_ONLY,
                        stringResource(R.string.settings_home_mode_home_only),
                        stringResource(R.string.settings_home_mode_home_only_summary),
                    ),
                ),
                selected = settings.homeMode,
            ) { mode -> viewModel.update { it.copy(homeMode = mode) } }
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_section_grid)) }
    item { HomeGridGroup(settings, viewModel) }

    item { SparkSectionHeader(stringResource(R.string.settings_section_labels)) }
    item {
        SparkGroup {
            toggle(
                title = stringResource(R.string.settings_home_labels),
                summary = stringResource(R.string.settings_home_labels_summary),
                checked = settings.showHomeLabels,
            ) { on -> viewModel.update { it.copy(showHomeLabels = on) } }
            toggle(
                title = stringResource(R.string.settings_dots),
                summary = stringResource(R.string.settings_dots_summary),
                checked = settings.notificationDots,
            ) { on -> viewModel.update { it.copy(notificationDots = on) } }
            if (settings.notificationDots) {
                toggle(
                    title = stringResource(R.string.settings_dot_counts),
                    summary = stringResource(R.string.settings_dot_counts_summary),
                    checked = settings.notificationCounts,
                ) { on -> viewModel.update { it.copy(notificationCounts = on) } }
            }
            toggle(
                title = stringResource(R.string.settings_page_indicator),
                summary = stringResource(R.string.settings_page_indicator_summary),
                checked = settings.showPageIndicator,
            ) { on -> viewModel.update { it.copy(showPageIndicator = on) } }
        }
    }
    item { NotificationAccessCard(settings, viewModel) }

    item { SparkSectionHeader(stringResource(R.string.settings_label_lines)) }
    item {
        SparkGroup {
            choices(
                options = listOf(
                    Choice(1, stringResource(R.string.settings_label_lines_one)),
                    Choice(2, stringResource(R.string.settings_label_lines_two)),
                ),
                selected = settings.labelLines,
            ) { lines -> viewModel.update { it.copy(labelLines = lines) } }
        }
    }

    item { SparkSectionHeader(stringResource(R.string.settings_pinned_shortcuts)) }
    item {
        SparkGroup {
            val summary = when (pinnedCount) {
                null -> null
                0 -> stringResource(R.string.settings_pinned_none)
                else -> pluralStringResource(R.plurals.settings_pinned_count, pinnedCount, pinnedCount)
            }
            link(stringResource(R.string.settings_pinned_shortcuts), summary, SparkSymbols.PushPin, onClick = onOpenPinned)
        }
    }
}

/** the grid controls under the preview they change, so a drag or a tap is seen as it happens */
@Composable
private fun HomeGridGroup(settings: LauncherSettings, viewModel: SettingsViewModel) {
    var liveScale by remember(settings.iconScale) { mutableFloatStateOf(settings.iconScale) }
    val screenClass by viewModel.screenClass.collectAsStateWithLifecycle()
    val grid = settings.grid(screenClass)
    SparkGroup {
        panel {
            GridPreview(grid, settings.showHomeLabels, liveScale)
            ScreenClassNote(screenClass)
        }
        panel {
            Stepper(stringResource(R.string.settings_columns), grid.homeColumns, GridLimits.HOME_COLUMNS) { value ->
                viewModel.updateGrid(screenClass) { it.copy(homeColumns = value) }
            }
        }
        panel {
            Stepper(stringResource(R.string.settings_rows), grid.homeRows, GridLimits.HOME_ROWS) { value ->
                viewModel.updateGrid(screenClass) { it.copy(homeRows = value) }
            }
        }
        panel {
            Stepper(
                stringResource(R.string.settings_dock),
                grid.dockSlots,
                GridLimits.DOCK_SLOTS,
                display = { if (it == 0) stringResource(R.string.settings_dock_hidden) else it.toString() },
            ) { value -> viewModel.updateGrid(screenClass) { it.copy(dockSlots = value) } }
        }
        panel {
            IconScaleSlider(settings.iconScale, onLiveChange = { liveScale = it }) { scale ->
                viewModel.update { it.copy(iconScale = scale) }
            }
        }
        toggle(
            title = stringResource(R.string.settings_subgrid),
            summary = stringResource(R.string.settings_subgrid_summary),
            checked = settings.subgridPositioning,
        ) { on -> viewModel.update { it.copy(subgridPositioning = on) } }
    }
}

private fun LazyListScope.drawerPage(settings: LauncherSettings, viewModel: SettingsViewModel) {
    item { SparkSectionHeader(stringResource(R.string.settings_section_grid)) }
    item { DrawerGridGroup(settings, viewModel) }
}

/** every hidden app, each with a way to show it again */
private fun LazyListScope.hiddenAppsPage(apps: List<HiddenApp>?, mode: HomeMode, onShow: (AppKey) -> Unit) {
    // home only mode hides and restores apps on the home screen, since its drawer is search only
    val homeOnly = mode == HomeMode.HOME_ONLY
    // nothing is drawn until apps have loaded, so the empty message never flashes before the list
    if (apps == null) return
    if (apps.isEmpty()) {
        item {
            SparkGroup {
                panel {
                    SparkEmptyNote(stringResource(if (homeOnly) R.string.settings_hidden_apps_empty_home_only else R.string.settings_hidden_apps_empty))
                }
            }
        }
        return
    }
    item {
        SparkGroup {
            apps.forEach { app ->
                val showLabel = stringResource(
                    if (homeOnly) R.string.settings_hidden_apps_show_named_home_only else R.string.settings_hidden_apps_show_named,
                    app.label,
                )
                info(
                    title = app.label,
                    summary = null,
                    key = app.key,
                    leading = { HiddenAppIcon(app.key) },
                    trailing = {
                        TextButton(
                            onClick = { onShow(app.key) },
                            // the button alone just says show, so talkback hears which app it brings back
                            modifier = Modifier.semantics { contentDescription = showLabel },
                        ) {
                            Text(stringResource(R.string.settings_hidden_apps_show))
                        }
                    },
                )
            }
        }
    }
    item { SparkFooter(stringResource(R.string.settings_hidden_apps_note)) }
}

@Composable
private fun HiddenAppIcon(key: AppKey) {
    val icon = rememberAppIcon(key, HiddenAppIconSize)
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(HiddenAppIconSize))
    } else {
        // a neutral plate keeps rows aligned while an icon loads
        Box(
            modifier = Modifier
                .size(HiddenAppIconSize)
                .background(SparkTokens.MarkColor, CircleShape),
        )
    }
}

private val HiddenAppIconSize = 40.dp

/** the same icon size setting as on the home page, shown here beside the drawer preview it changes */
@Composable
private fun DrawerGridGroup(settings: LauncherSettings, viewModel: SettingsViewModel) {
    var liveScale by remember(settings.iconScale) { mutableFloatStateOf(settings.iconScale) }
    val screenClass by viewModel.screenClass.collectAsStateWithLifecycle()
    val columns = settings.grid(screenClass).drawerColumns
    val hasWorkProfile by viewModel.hasWorkProfile.collectAsStateWithLifecycle()
    val hasPrivateSpace by viewModel.hasPrivateSpace.collectAsStateWithLifecycle()
    // the same tabs the drawer shows: personal always, work when split off, and private space whenever it exists
    val tabCount = 1 + (if (hasWorkProfile && settings.drawerProfileTabs) 1 else 0) + (if (hasPrivateSpace) 1 else 0)
    SparkGroup {
        panel {
            DrawerPreview(columns, liveScale, settings.showDrawerLabels, tabCount = tabCount)
            ScreenClassNote(screenClass)
        }
        panel {
            Stepper(stringResource(R.string.settings_columns), columns, GridLimits.DRAWER_COLUMNS) { value ->
                // drawer columns need no reflow, since nothing is placed in the drawer
                viewModel.update { current -> current.withGrid(screenClass, current.grid(screenClass).copy(drawerColumns = value)) }
            }
        }
        panel {
            IconScaleSlider(settings.iconScale, onLiveChange = { liveScale = it }) { scale ->
                viewModel.update { it.copy(iconScale = scale) }
            }
        }
        toggle(
            title = stringResource(R.string.settings_drawer_labels),
            summary = stringResource(R.string.settings_drawer_labels_summary),
            checked = settings.showDrawerLabels,
        ) { on -> viewModel.update { it.copy(showDrawerLabels = on) } }
        toggle(
            title = stringResource(R.string.settings_drawer_fast_scroller),
            summary = stringResource(R.string.settings_drawer_fast_scroller_summary),
            checked = settings.drawerFastScroller,
        ) { on -> viewModel.update { it.copy(drawerFastScroller = on) } }
        if (hasWorkProfile) {
            toggle(
                title = stringResource(R.string.settings_drawer_profile_tabs),
                summary = stringResource(R.string.settings_drawer_profile_tabs_summary),
                checked = settings.drawerProfileTabs,
            ) { on -> viewModel.update { it.copy(drawerProfileTabs = on) } }
        }
    }
}

/** each screen size keeps its own grid, so the grid controls say which one they are changing */
@Composable
private fun ScreenClassNote(screenClass: ScreenClass) {
    Text(
        text = stringResource(
            when (screenClass) {
                ScreenClass.COMPACT -> R.string.settings_grid_for_compact
                ScreenClass.LARGE -> R.string.settings_grid_for_large
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    range: IntRange,
    display: @Composable (Int) -> String = { it.toString() },
    onChange: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // each step ticks, so the count can be felt as well as read
    val step = { next: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onChange(next)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = { step(value - 1) }, enabled = value > range.first) {
            Icon(SparkSymbols.Remove, contentDescription = stringResource(R.string.settings_decrease, label))
        }
        Text(display(value), style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
        IconButton(onClick = { step(value + 1) }, enabled = value < range.last) {
            Icon(SparkSymbols.Add, contentDescription = stringResource(R.string.settings_increase, label))
        }
    }
}

@Composable
private fun IconScaleSlider(scale: Float, onLiveChange: (Float) -> Unit, onChange: (Float) -> Unit) {
    // keyed on the stored value so a change made elsewhere moves the thumb too
    val state = remember(scale) {
        SliderState(
            value = scale * 100f,
            steps = 11,
            trackRange = GridLimits.ICON_SCALE_MIN * 100f..GridLimits.ICON_SCALE_MAX * 100f,
        )
    }
    val haptics = LocalHapticFeedback.current
    SettingLabel(stringResource(R.string.settings_icon_size, state.value.roundToInt()))
    Slider(
        state = state,
        onValueChange = {
            // the slider snaps to steps, so a tick marks each one the thumb reaches
            if (it.roundToInt() != state.value.roundToInt()) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            state.value = it
            // only the preview follows the drag; the setting itself is written on release
            onLiveChange(it.roundToInt() / 100f)
        },
        // icons re-render once per release instead of once per frame of the drag
        onValueChangeFinished = { onChange(state.value.roundToInt() / 100f) },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

/** preset swatches for a quick pick, plus a hue slider for anything in between */
@Composable
private fun SeedColorPicker(selected: Int, onSelect: (Int) -> Unit, onPreview: (Int) -> Unit, onCommit: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SwatchColors.forEach { color ->
            val description = stringResource(R.string.settings_color_swatch, "#%06X".format(color and 0xFFFFFF))
            val swatch = Color(color)
            // 48dp is material's minimum touch target; the swatches pick one color, so they read as radio buttons
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(swatch, CircleShape)
                    .border(
                        width = if (color == selected) 3.dp else 0.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                    )
                    .selectable(selected = color == selected, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                // the swatches run from yellow to deep purple, so the check takes whichever of black
                // and white stands out against its own swatch
                val check = if (swatch.luminance() > 0.4f) Color.Black else Color.White
                if (color == selected) Icon(SparkSymbols.Check, contentDescription = null, tint = check)
            }
        }
    }
    val hue = remember(selected) { SliderState(value = hueOf(selected), trackRange = 0f..359f) }
    SettingLabel(stringResource(R.string.settings_hue))
    Slider(
        state = hue,
        onValueChange = {
            hue.value = it
            // the theme follows the slider live; only the final hue is written to storage
            onPreview(seedFromHue(it))
        },
        onValueChangeFinished = { onCommit(seedFromHue(hue.value)) },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** the same saturation and value for every hue, so the slider only ever changes the color family */
private fun seedFromHue(hue: Float): Int = Color.hsv(hue, 0.55f, 0.7f).toArgb()

private fun hueOf(argb: Int): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    return hsv[0]
}

/** the main palette roles as swatches, so a style change is visible before leaving settings */
@Composable
private fun PalettePreview() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer, scheme.surfaceContainerHighest)
            .forEach { color -> Box(modifier = Modifier.size(32.dp).background(color, CircleShape)) }
    }
}

@Composable
private fun IconPreviewRow(viewModel: SettingsViewModel) {
    val apps by viewModel.previewApps.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { key ->
            val icon = rememberAppIcon(key, BaseIconSize)
            Box(modifier = Modifier.size(BaseIconSize)) {
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(BaseIconSize))
            }
        }
    }
}

@Composable
private fun IconShapeRow(selected: IconShape, onSelect: (IconShape) -> Unit) {
    SettingLabel(stringResource(R.string.settings_icon_shape))
    val labels = mapOf(
        IconShape.CIRCLE to stringResource(R.string.settings_shape_circle),
        IconShape.SQUIRCLE to stringResource(R.string.settings_shape_squircle),
        IconShape.ROUNDED to stringResource(R.string.settings_shape_rounded),
        IconShape.SQUARE to stringResource(R.string.settings_shape_square),
        IconShape.TEARDROP to stringResource(R.string.settings_shape_teardrop),
    )
    val base = LocalIconStyle.current
    // full width before the scroll keeps that width as a minimum, so the shapes center like the
    // preview above when they fit and still scroll when a narrow screen or large text overflows
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        IconShape.entries.forEach { shape ->
            val outline = rememberIconShape(base.copy(shape = shape, cornerPercent = if (shape == IconShape.ROUNDED) 30 else base.cornerPercent))
            val isSelected = shape == selected
            // the shapes pick one outline, so each reads as a radio button to talkback
            Column(
                modifier = Modifier
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(shape) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else SparkTokens.MarkColor,
                            outline,
                        ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    labels.getValue(shape),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** the icon pack choice as a segment that opens the pack picker */
// lowercase like the design module's row builders it sits beside
@Suppress("ComposableNaming")
@Composable
private fun SparkGroupScope.iconPackLink(selected: String?, viewModel: SettingsViewModel) = entry { shapes ->
    IconPackRow(selected, viewModel, shapes)
}

@Composable
private fun IconPackRow(selected: String?, viewModel: SettingsViewModel, shapes: ListItemShapes) {
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    val none = stringResource(R.string.settings_icon_pack_none)
    // a chosen pack that was uninstalled reads as app icons, which is what is showing; the choice
    // itself is kept so reinstalling the pack brings its icons back
    val active = packs?.firstOrNull { it.packageName == selected }
    val current = active?.label ?: none
    SegmentedListItem(
        onClick = { choosing = true },
        shapes = shapes,
        colors = groupRowColors(),
        modifier = RowModifier,
        verticalAlignment = RowAlignment,
        supportingContent = { Text(current) },
    ) { Text(stringResource(R.string.settings_icon_pack)) }
    if (choosing) {
        val choices = listOf(Choice<String?>(null, none)) + packs.orEmpty().map { Choice<String?>(it.packageName, it.label) }
        SparkChoiceDialog(
            title = stringResource(R.string.settings_icon_pack),
            choices = choices,
            selected = active?.packageName,
            onSelect = { pkg ->
                choosing = false
                viewModel.update { it.copy(iconPack = pkg) }
            },
            onDismiss = { choosing = false },
            // with no packs the only choice is app icons, so the dialog also says where packs come from
            note = if (packs?.isEmpty() == true) stringResource(R.string.settings_icon_pack_empty) else null,
        )
    }
}

@Composable
private fun CornerSlider(percent: Int, onChange: (Int) -> Unit) {
    val state = remember(percent) { SliderState(value = percent.toFloat(), trackRange = 0f..50f) }
    SettingLabel(stringResource(R.string.settings_corner_radius, state.value.roundToInt()))
    Slider(
        state = state,
        onValueChange = { state.value = it },
        // icons re-render once per release instead of once per frame of the drag
        onValueChangeFinished = { onChange(state.value.roundToInt()) },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

private fun Context.findActivity(): android.app.Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}
