package dev.gearturner.sparklauncher

import android.app.UiModeManager
import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gearturner.sparklauncher.core.apps.di.ApplicationScope
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.model.ThemeMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * hands spark's light, dark, or system choice to android as the app's own night mode. the system
 * keeps it between launches and applies it before a window is created, so settings opens in the
 * chosen theme instead of showing the system's for a frame while the stored settings load.
 */
@Singleton
class ThemeModeSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        val manager = context.getSystemService(UiModeManager::class.java) ?: return
        scope.launch {
            // runs at start too, so a choice made before this existed, or restored from a backup, takes hold
            settings.settings
                .map { it.themeMode }
                .distinctUntilChanged()
                .collect { mode ->
                    try {
                        manager.setApplicationNightMode(mode.toNightMode())
                    } catch (e: RuntimeException) {
                        // the window then falls back to the system's night mode, as before
                        Log.w(TAG, "could not set the app night mode", e)
                    }
                }
        }
    }

    private companion object {
        const val TAG = "ThemeModeSync"
    }
}

internal fun ThemeMode.toNightMode(): Int = when (this) {
    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
}
