package dev.gearturner.sparklauncher.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class HomeMode {
    /** pixel style: home pages hold favorites and a swipe up opens the drawer */
    DRAWER,
    /** iphone style: every app lives on the home pages */
    HOME_ONLY,
}

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class ColorSource {
    /** material you colors taken from the current wallpaper */
    WALLPAPER,
    /** colors generated from [LauncherSettings.seedColor] */
    CUSTOM,
}

/** the material palette styles the pixel's wallpaper and style picker offers */
@Serializable
enum class PaletteStyleOption { TONAL_SPOT, VIBRANT, EXPRESSIVE, FIDELITY, MONOCHROME }

@Serializable
enum class IconShape {
    CIRCLE,
    SQUIRCLE,
    /** a rounded square whose corners follow [LauncherSettings.iconCornerRadiusPercent] */
    ROUNDED,
    SQUARE,
    TEARDROP,
}

/**
 * the two size classes that keep their own grid and layout. the split follows the smallest screen
 * width, which a rotation leaves alone but a fold changes, so a closed foldable is [COMPACT] and an
 * open one is [LARGE].
 */
@Serializable
enum class ScreenClass {
    COMPACT,
    LARGE,
    ;

    companion object {
        /** the platform's own cutoff between phone and tablet layouts */
        const val LARGE_MIN_WIDTH_DP = 600

        fun of(smallestWidthDp: Int): ScreenClass = if (smallestWidthDp >= LARGE_MIN_WIDTH_DP) LARGE else COMPACT
    }
}

/** the grid counts one screen class uses; each class keeps its own so folding never rearranges the other */
@Serializable
data class GridProfile(
    val homeColumns: Int,
    val homeRows: Int,
    val dockSlots: Int,
    val drawerColumns: Int,
) {
    fun sanitized(): GridProfile = GridProfile(
        homeColumns = homeColumns.coerceIn(GridLimits.HOME_COLUMNS),
        homeRows = homeRows.coerceIn(GridLimits.HOME_ROWS),
        dockSlots = dockSlots.coerceIn(GridLimits.DOCK_SLOTS),
        drawerColumns = drawerColumns.coerceIn(GridLimits.DRAWER_COLUMNS),
    )

    companion object {
        /** a tablet or open foldable has room for more columns than a phone at the same icon size */
        val LARGE_DEFAULT = GridProfile(homeColumns = 6, homeRows = 5, dockSlots = 6, drawerColumns = 6)
    }
}

/**
 * every user preference in one immutable value.
 * new fields must have defaults so settings written by older versions still decode.
 */
@Serializable
data class LauncherSettings(
    val homeMode: HomeMode = HomeMode.DRAWER,
    // these four flat fields are the compact grid; they predate screen classes and stay flat so
    // settings files written by older versions keep decoding to the same grid
    val homeColumns: Int = 4,
    val homeRows: Int = 5,
    val dockSlots: Int = 4,
    val drawerColumns: Int = 4,
    /** the grid open foldables and tablets use */
    val largeGrid: GridProfile = GridProfile.LARGE_DEFAULT,
    /**
     * keys of layouts that have been set up once. a layout is copied from its twin only the first time
     * it is shown, so one the user empties on purpose stays empty
     */
    val seededLayouts: Set<String> = emptySet(),
    val iconScale: Float = 1f,
    val showHomeLabels: Boolean = true,
    /** the row of dots under home showing which page is in view; off gives the grid that height */
    val showPageIndicator: Boolean = true,
    /** drops and widget resizing snap to half cells, so items can sit between grid cells */
    val subgridPositioning: Boolean = false,
    /** a dot on apps with notifications; needs notification access, granted in system settings */
    val notificationDots: Boolean = true,
    /** shows how many notifications in place of the plain dot; only matters while dots are on */
    val notificationCounts: Boolean = false,
    val showDrawerLabels: Boolean = true,
    /** gives work apps their own drawer tab; only matters while a work profile exists, and private space keeps its tab either way */
    val drawerProfileTabs: Boolean = true,
    /** a letter strip along the drawer's edge for jumping through the alphabetical list */
    val drawerFastScroller: Boolean = true,
    /** stops moving, adding, removing, and resizing on home and the dock, so a stray drag changes nothing */
    val homeLocked: Boolean = false,
    /** long names wrap onto a second line instead of being cut off */
    val labelLines: Int = 1,
    val iconShape: IconShape = IconShape.CIRCLE,
    /** used by [IconShape.ROUNDED]; 50 is a circle and 0 a square, matching how the slider reads */
    val iconCornerRadiusPercent: Int = 30,
    /** tints icons to the palette with each app's monochrome layer, like android 13 themed icons */
    val themedIcons: Boolean = false,
    /** builds a monochrome version for apps that ship none; off leaves those apps in full color */
    val themedIconFallback: Boolean = true,
    /** package of the chosen icon pack, or null for the apps' own icons */
    val iconPack: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.WALLPAPER,
    /** argb; a calm blue close to the pixel's default accent */
    val seedColor: Int = DEFAULT_SEED_COLOR,
    val paletteStyle: PaletteStyleOption = PaletteStyleOption.TONAL_SPOT,
    /** set once the starter layout is written so clearing the home screen does not bring it back */
    val defaultLayoutApplied: Boolean = false,
    /**
     * set once the introduction is finished or skipped, and the only thing that decides whether home
     * shows it. files from before it existed lack this, so anyone updating sees the introduction once too.
     */
    val onboardingDone: Boolean = false,
    val gestures: GestureSettings = GestureSettings(),
    /** off until the user grants contacts access, so search never reads contacts unasked */
    val searchContacts: Boolean = false,
    val searchShortcuts: Boolean = true,
    val searchSettings: Boolean = true,
    /** a row that hands the query to the user's own search app; nothing leaves spark until it is tapped */
    val searchWeb: Boolean = true,
) {
    /** clamps values a hand-edited or imported file could push out of the supported range */
    fun sanitized(): LauncherSettings = copy(
        homeColumns = homeColumns.coerceIn(GridLimits.HOME_COLUMNS),
        homeRows = homeRows.coerceIn(GridLimits.HOME_ROWS),
        dockSlots = dockSlots.coerceIn(GridLimits.DOCK_SLOTS),
        drawerColumns = drawerColumns.coerceIn(GridLimits.DRAWER_COLUMNS),
        largeGrid = largeGrid.sanitized(),
        iconScale = iconScale.coerceIn(GridLimits.ICON_SCALE_MIN, GridLimits.ICON_SCALE_MAX),
        iconCornerRadiusPercent = iconCornerRadiusPercent.coerceIn(0, 50),
        labelLines = labelLines.coerceIn(1, 2),
        // an imported file could carry a transparent seed, which would generate a broken palette
        seedColor = seedColor or OPAQUE,
        iconPack = iconPack?.takeIf { it.isNotBlank() && it.length <= MAX_PACKAGE_LENGTH },
        gestures = gestures.sanitized(),
    )

    /**
     * whether home is kept filled with every app. it waits for the starter layout, which is only
     * written to an empty home, so filling home first would leave the dock without its apps.
     */
    val fillsHomeWithApps: Boolean get() = homeMode == HomeMode.HOME_ONLY && defaultLayoutApplied

    /** the grid counts [screenClass] uses */
    fun grid(screenClass: ScreenClass): GridProfile = when (screenClass) {
        ScreenClass.COMPACT -> GridProfile(homeColumns, homeRows, dockSlots, drawerColumns)
        ScreenClass.LARGE -> largeGrid
    }

    /** a copy with [screenClass] using [profile], leaving the other class's grid as it was */
    fun withGrid(screenClass: ScreenClass, profile: GridProfile): LauncherSettings = when (screenClass) {
        ScreenClass.COMPACT -> copy(
            homeColumns = profile.homeColumns,
            homeRows = profile.homeRows,
            dockSlots = profile.dockSlots,
            drawerColumns = profile.drawerColumns,
        )
        ScreenClass.LARGE -> copy(largeGrid = profile)
    }

    /** the corner percent the current shape implies, for plates and placeholders drawn behind icons */
    val effectiveCornerPercent: Int
        get() = when (iconShape) {
            IconShape.CIRCLE -> 50
            IconShape.SQUARE -> 0
            IconShape.SQUIRCLE -> 40
            IconShape.TEARDROP -> 35
            IconShape.ROUNDED -> iconCornerRadiusPercent
        }

    companion object {
        const val DEFAULT_SEED_COLOR: Int = 0xFF4A6FA5.toInt()
        private const val OPAQUE: Int = 0xFF000000.toInt()
        // android package names are capped well below this; anything longer is not a real package
        private const val MAX_PACKAGE_LENGTH = 255
    }
}

object GridLimits {
    val HOME_COLUMNS = 3..8
    val HOME_ROWS = 3..9
    val DOCK_SLOTS = 0..7
    val DRAWER_COLUMNS = 3..7
    const val ICON_SCALE_MIN = 0.7f
    const val ICON_SCALE_MAX = 1.3f
}
