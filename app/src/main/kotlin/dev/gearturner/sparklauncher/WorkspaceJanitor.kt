package dev.gearturner.sparklauncher

import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.di.ApplicationScope
import dev.gearturner.sparklauncher.core.data.AppOverridesRepository
import dev.gearturner.sparklauncher.core.data.LayoutId
import dev.gearturner.sparklauncher.core.data.ScreenClassSource
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.data.ShortcutPlacement
import dev.gearturner.sparklauncher.core.data.WorkspaceRepository
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.feature.widgets.WidgetHostManager
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * keeps layouts consistent with the apps actually installed. uninstalled apps leave every layout;
 * apps that are only unavailable, such as on removed storage or in a paused work profile, keep
 * their spots because they come back. hidden apps leave every layout, along with their pinned
 * shortcuts and widgets. in home only mode, every visible app is kept on home.
 */
@Singleton
class WorkspaceJanitor @Inject constructor(
    private val apps: AppsRepository,
    private val workspace: WorkspaceRepository,
    private val shortcutPlacement: ShortcutPlacement,
    private val settings: SettingsRepository,
    private val overrides: AppOverridesRepository,
    private val screens: ScreenClassSource,
    // injected so the host exists from process start and frees ids of widgets removed here
    @Suppress("unused") private val widgetHost: WidgetHostManager,
    @ApplicationScope private val scope: CoroutineScope,
) {
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            apps.packageRemovals.collect { (packageName, serial) ->
                shortcutPlacement.releasePins(workspace.removePackage(packageName, serial))
            }
        }
        scope.launch {
            // runs at start too, so apps hidden before this existed are cleared from home as well
            overrides.overrides
                .map { all -> all.filterValues { it.hidden }.keys }
                .distinctUntilChanged()
                .collect { hidden -> shortcutPlacement.releasePins(workspace.removeHidden(hidden)) }
        }
        scope.launch {
            // only the layout on screen is synced; the other class's catches up when it is shown, because
            // a fold changes the screen class and fires this again
            combine(settings.settings, apps.apps.filterNotNull(), overrides.overrides, screens.screenClass) { current, installed, appOverrides, screenClass ->
                if (current.homeMode != HomeMode.HOME_ONLY) return@combine null
                val collator = Collator.getInstance()
                // hidden apps, apps the user removed, and private apps stay off home in this mode
                val visible = installed.filter { it.canLeaveDrawer }
                    .filterNot { appOverrides[it.key]?.let { o -> o.hidden || o.homeRemoved } == true }
                    .sortedWith { a, b -> collator.compare(appOverrides[a.key]?.customLabel ?: a.label, appOverrides[b.key]?.customLabel ?: b.label) }
                    .map { it.key }
                val grid = current.grid(screenClass)
                HomeOnlySync(LayoutId.of(HomeMode.HOME_ONLY, screenClass), visible, grid.homeColumns, grid.homeRows)
            }
                .filterNotNull()
                // installs and settings changes arrive in bursts; one sync after they settle is enough
                .debounce(SYNC_DEBOUNCE_MS)
                .collect { sync -> workspace.syncHomeOnly(sync.layout, sync.apps, sync.columns, sync.rows) }
        }
    }

    private data class HomeOnlySync(val layout: LayoutId, val apps: List<AppKey>, val columns: Int, val rows: Int)

    private companion object {
        const val SYNC_DEBOUNCE_MS = 300L
    }
}
