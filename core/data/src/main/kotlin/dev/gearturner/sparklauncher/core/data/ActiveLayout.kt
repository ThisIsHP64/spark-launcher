package dev.gearturner.sparklauncher.core.data

import dev.gearturner.sparklauncher.core.model.GridProfile
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.ScreenClass
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * each home mode keeps its own layout on each screen class, so switching modes or folding the
 * phone never rearranges another layout. the compact keys predate screen classes and stay as they
 * were, so existing layouts carry over unchanged.
 */
enum class LayoutId(val key: String, val mode: HomeMode, val screenClass: ScreenClass) {
    DRAWER("drawer", HomeMode.DRAWER, ScreenClass.COMPACT),
    HOME("home", HomeMode.HOME_ONLY, ScreenClass.COMPACT),
    DRAWER_LARGE("drawer_large", HomeMode.DRAWER, ScreenClass.LARGE),
    HOME_LARGE("home_large", HomeMode.HOME_ONLY, ScreenClass.LARGE),
    ;

    /** the same mode on the other screen class */
    val twin: LayoutId
        get() = of(mode, if (screenClass == ScreenClass.COMPACT) ScreenClass.LARGE else ScreenClass.COMPACT)

    /**
     * where an empty layout is copied from the first time it is shown, in order of preference. the
     * twin carries the user's arrangement across a fold; a home only layout otherwise starts from
     * the drawer mode layout, so the arrangement carries over between modes as well.
     */
    val seedSources: List<LayoutId>
        get() = when (mode) {
            HomeMode.DRAWER -> listOf(twin)
            HomeMode.HOME_ONLY -> listOf(twin, of(HomeMode.DRAWER, screenClass), of(HomeMode.DRAWER, twin.screenClass))
        }

    companion object {
        fun of(mode: HomeMode, screenClass: ScreenClass): LayoutId =
            entries.first { it.mode == mode && it.screenClass == screenClass }

        fun of(screenClass: ScreenClass): List<LayoutId> = entries.filter { it.screenClass == screenClass }
    }
}

/** which layout the home screen shows and edits right now, and the bookkeeping each layout needs */
interface ActiveLayout {
    val layout: Flow<LayoutId>
    suspend fun current(): LayoutId

    /** the grid [layout] is drawn on, which belongs to its screen class */
    suspend fun grid(layout: LayoutId): GridProfile

    /** whether [layout] was already set up once, so an empty one is left empty rather than copied again */
    suspend fun isSeeded(layout: LayoutId): Boolean
    suspend fun markSeeded(layout: LayoutId)
}

class SettingsActiveLayout @Inject constructor(
    private val settings: SettingsRepository,
    private val screens: ScreenClassSource,
) : ActiveLayout {
    override val layout: Flow<LayoutId> = combine(
        settings.settings.map { it.homeMode }.distinctUntilChanged(),
        screens.screenClass,
    ) { mode, screenClass -> LayoutId.of(mode, screenClass) }
        .distinctUntilChanged()

    override suspend fun current(): LayoutId = LayoutId.of(settings.current().homeMode, screens.screenClass.value)

    override suspend fun grid(layout: LayoutId): GridProfile = settings.current().grid(layout.screenClass)

    override suspend fun isSeeded(layout: LayoutId): Boolean = layout.key in settings.current().seededLayouts

    override suspend fun markSeeded(layout: LayoutId) {
        settings.update { it.copy(seededLayouts = it.seededLayouts + layout.key) }
    }
}
