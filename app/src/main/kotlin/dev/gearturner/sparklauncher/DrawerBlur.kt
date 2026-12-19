package dev.gearturner.sparklauncher

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * blurs the home screen layer in step with the sheet over it, the drawer or the widget picker, as
 * the wallpaper behind it is blurred. [amount] runs from 0 with no sheet to 1 with one fully open,
 * and is read inside the graphics layer so dragging only redraws, never recomposes.
 */
@Composable
fun Modifier.blurBehindSheets(amount: () -> Float): Modifier {
    val maxRadiusPx = with(LocalDensity.current) { LauncherTokens.DrawerHomeBlur.toPx() }
    return graphicsLayer {
        val radius = amount().coerceIn(0f, 1f) * maxRadiusPx
        // decal keeps icons near the screen edge from smearing into a solid band
        renderEffect = if (radius >= 1f) BlurEffect(radius, radius, TileMode.Decal) else null
    }
}

/**
 * whether the system will blur behind the launcher window right now. android turns cross window
 * blur off in battery saver and on some devices, and the drawer needs to know so it can stop being
 * see through when nothing behind it is blurred.
 */
@Composable
fun rememberCrossWindowBlurEnabled(): Boolean {
    val view = LocalView.current
    val windowManager = remember(view) { view.context.getSystemService(WindowManager::class.java) } ?: return false
    var enabled by remember(windowManager) { mutableStateOf(windowManager.isCrossWindowBlurEnabled) }
    DisposableEffect(windowManager) {
        val listener = java.util.function.Consumer<Boolean> { enabled = it }
        windowManager.addCrossWindowBlurEnabledListener(view.context.mainExecutor, listener)
        onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}

/**
 * blurs the system wallpaper behind the launcher window, which compose cannot reach because it is
 * drawn by another window, as far as [amount] says, from 0 with no sheet open to 1 with one fully
 * open. it stays off while [blurEnabled] is false.
 */
@Composable
fun WallpaperBlurEffect(amount: () -> Float, blurEnabled: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val maxRadiusPx = with(LocalDensity.current) { LauncherTokens.DrawerWallpaperBlur.toPx() }

    DisposableEffect(window) {
        onDispose { window.setBackgroundBlurRadius(0) }
    }

    LaunchedEffect(window, blurEnabled, maxRadiusPx) {
        if (!blurEnabled) {
            window.setBackgroundBlurRadius(0)
            return@LaunchedEffect
        }
        snapshotFlow { (amount().coerceIn(0f, 1f) * maxRadiusPx).roundToInt() }
            .distinctUntilChanged()
            .collect { radius -> window.setBackgroundBlurRadius(radius) }
    }
}
