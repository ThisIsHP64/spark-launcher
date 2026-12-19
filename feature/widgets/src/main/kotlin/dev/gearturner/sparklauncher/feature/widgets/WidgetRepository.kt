package dev.gearturner.sparklauncher.feature.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.ProfilesRepository
import dev.gearturner.sparklauncher.core.model.ProfileKind
import dev.gearturner.sparklauncher.core.apps.di.ApplicationScope
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.WidgetSizeSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** one widget an app offers, with its sizes already in dp */
data class WidgetProvider(
    val key: AppKey,
    val info: AppWidgetProviderInfo,
    val label: String,
    val description: String?,
    val sizeSpec: WidgetSizeSpec,
    /** true when the widget must be set up before it is placed */
    val needsConfiguration: Boolean,
    /** true when the provider lets its setup screen be opened again later */
    val reconfigurable: Boolean,
    /** true when the provider asks launchers to leave it out of the regular widget list */
    val hiddenFromPicker: Boolean = false,
    /** true when the setup screen builds a whole new widget, so the picker offers it as a create entry */
    val creates: Boolean = false,
)

@Singleton
class WidgetRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
    private val hostManager: WidgetHostManager,
    private val profiles: ProfilesRepository,
    apps: AppsRepository,
    @ApplicationScope scope: CoroutineScope,
) {
    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** every widget from every profile but private space, whose apps stay in the drawer, refreshed when apps change */
    val providers: StateFlow<List<WidgetProvider>> = merge(apps.packageChanges.map { }, refreshRequests)
        .onStart { emit(Unit) }
        .conflate()
        .map { load() }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }

    fun provider(key: AppKey): WidgetProvider? = providers.value.firstOrNull { it.key == key }

    /** reads a placed widget's provider straight from the system, which works before the list loads */
    fun providerFor(appWidgetId: Int): WidgetProvider? = hostManager.info(appWidgetId)?.let { toProvider(it) }

    fun toProvider(info: AppWidgetProviderInfo, createScreens: Set<ComponentName> = createScreens()): WidgetProvider {
        val density = context.resources.displayMetrics.density
        fun dp(px: Int) = if (px <= 0) 0f else px / density
        val features = info.widgetFeatures
        val optional = features and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        val reconfigurable = features and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
        val hidden = features and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
        val spec = WidgetSizeSpec(
            minWidthDp = dp(info.minWidth),
            minHeightDp = dp(info.minHeight),
            minResizeWidthDp = dp(info.minResizeWidth),
            minResizeHeightDp = dp(info.minResizeHeight),
            maxResizeWidthDp = dp(info.maxResizeWidth),
            maxResizeHeightDp = dp(info.maxResizeHeight),
            targetCellWidth = info.targetCellWidth,
            targetCellHeight = info.targetCellHeight,
            resizableHorizontally = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
            resizableVertically = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        )
        return WidgetProvider(
            key = AppKey(info.provider.packageName, info.provider.className, userManager.getSerialNumberForUser(info.profile)),
            info = info,
            label = info.loadLabel(context.packageManager)?.trim().orEmpty().ifEmpty { info.provider.className },
            description = info.loadDescription(context)?.toString()?.trim()?.ifEmpty { null },
            sizeSpec = spec,
            needsConfiguration = info.configure != null && !optional,
            reconfigurable = info.configure != null && reconfigurable,
            hiddenFromPicker = hidden,
            creates = info.configure != null && info.configure in createScreens,
        )
    }

    /**
     * setup screens that answer the launcher create action. pixel launcher shows these as a create
     * button in place of the hidden widget, and opens them through the normal widget setup flow.
     */
    // the create action is declared in the manifest's queries
    @Suppress("QueryPermissionsNeeded")
    private fun createScreens(): Set<ComponentName> = try {
        context.packageManager.queryIntentActivities(Intent(ACTION_CREATE_WIDGET), 0)
            .mapTo(HashSet()) { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
    } catch (e: RuntimeException) {
        // without the create entries the picker still lists every other widget
        Log.w(TAG, "could not look up widget create screens", e)
        emptySet()
    }

    private fun load(): List<WidgetProvider> {
        val creators = createScreens()
        return launcherApps.profiles
            .filter { profiles.kindOf(it) != ProfileKind.PRIVATE }
            .flatMap { user -> loadProfile(user, creators) }
    }

    private fun loadProfile(user: UserHandle, creators: Set<ComponentName>): List<WidgetProvider> =
        try {
            hostManager.appWidgetManager.getInstalledProvidersForProfile(user).map { toProvider(it, creators) }
        } catch (e: RuntimeException) {
            // a locked profile must not hide the widgets of every other profile
            Log.w(TAG, "could not list widgets for a profile", e)
            emptyList()
        }

    private companion object {
        const val TAG = "WidgetRepository"
        const val ACTION_CREATE_WIDGET = "com.android.launcher3.widgets.ACTION_CREATE"
    }
}
