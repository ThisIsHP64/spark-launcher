package dev.gearturner.sparklauncher.core.design

import androidx.compose.runtime.mutableDoubleStateOf
import android.app.WallpaperColors
import android.app.UiModeManager
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamicColorScheme
import dev.gearturner.sparklauncher.core.model.ColorSource
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.PaletteStyleOption
import dev.gearturner.sparklauncher.core.model.ThemeMode

/** whether the resolved theme is dark, after the user's light, dark, or system choice */
val LocalSparkDarkTheme = staticCompositionLocalOf { false }

/**
 * material you colors. wallpaper colors with the tonal spot style use the system's own scheme so
 * spark matches the rest of the phone exactly; every other combination is generated from a seed,
 * either the wallpaper's main color or one the user picked.
 */
@Composable
fun SparkTheme(
    settings: LauncherSettings = LauncherSettings(),
    content: @Composable () -> Unit,
) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val wallpaperSeed = rememberWallpaperSeed()
    val contrast = rememberSystemContrast()
    val useSystemScheme = settings.colorSource == ColorSource.WALLPAPER && settings.paletteStyle == PaletteStyleOption.TONAL_SPOT
    val seed = when (settings.colorSource) {
        ColorSource.WALLPAPER -> wallpaperSeed ?: Color(settings.seedColor)
        ColorSource.CUSTOM -> Color(settings.seedColor)
    }
    val colors = remember(useSystemScheme, seed, dark, settings.paletteStyle, contrast, context) {
        if (useSystemScheme) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            // the 2025 spec is what the system's own scheme follows on current android, so a custom seed
            // or palette style changes only the colors, never the rules that place them
            dynamicColorScheme(
                seedColor = seed,
                isDark = dark,
                isAmoled = false,
                style = settings.paletteStyle.toKolor(),
                contrastLevel = contrast,
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
        }
    }
    val dotColor = remember(colors, settings.paletteStyle, dark) { colors.notificationDotColor(settings.paletteStyle, dark) }
    CompositionLocalProvider(LocalSparkDarkTheme provides dark, LocalSparkNotificationDotColor provides dotColor) {
        // the expressive theme brings the springier motion and rounder shapes current pixel software uses
        MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), content = content)
    }
}

/**
 * the plate and glyph colors for themed icons, mirroring the pixel: a light accent plate with a
 * deep glyph in light mode, and a dark neutral plate with a light accent glyph in dark mode
 */
fun ColorScheme.themedIconColors(dark: Boolean): Pair<Int, Int> =
    if (dark) surfaceContainerHighest.toArgb() to primary.toArgb() else primaryContainer.toArgb() to onPrimaryContainer.toArgb()

/** the wallpaper's main color, updated live when the wallpaper changes */
@Composable
private fun rememberWallpaperSeed(): Color? {
    val context = LocalContext.current
    val manager = remember(context) { WallpaperManager.getInstance(context) }
    var colors by remember(manager) { mutableStateOf(readColors(manager)) }
    DisposableEffect(manager) {
        val listener = WallpaperManager.OnColorsChangedListener { changed, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) colors = changed
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return colors?.primaryColor?.toArgb()?.let(::Color)
}

/**
 * the contrast level picked in the system's accessibility settings, updated live. the system scheme
 * applies it by itself; generated schemes need it passed in.
 */
@Composable
private fun rememberSystemContrast(): Double {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return contrastLevel(Build.VERSION.SDK_INT) { 0f }
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(UiModeManager::class.java) } ?: return 0.0
    var level by remember(manager) { mutableDoubleStateOf(contrastLevel(Build.VERSION.SDK_INT) { manager.contrast }) }
    DisposableEffect(manager) {
        val listener = UiModeManager.ContrastChangeListener { changed ->
            level = contrastLevel(Build.VERSION.SDK_INT) { changed }
        }
        manager.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { manager.removeContrastChangeListener(listener) }
    }
    return level
}

/**
 * the contrast to generate a scheme with. android 14 added the setting; before it every scheme is
 * standard contrast, and a reading outside the documented range is clamped back into it.
 */
internal fun contrastLevel(sdk: Int, read: () -> Float): Double =
    if (sdk < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) 0.0 else read().toDouble().coerceIn(-1.0, 1.0)

private fun readColors(manager: WallpaperManager): WallpaperColors? = try {
    manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
} catch (e: RuntimeException) {
    // some live wallpapers report nothing; the user's seed color stands in
    null
}

private fun PaletteStyleOption.toKolor(): PaletteStyle = when (this) {
    PaletteStyleOption.TONAL_SPOT -> PaletteStyle.TonalSpot
    PaletteStyleOption.VIBRANT -> PaletteStyle.Vibrant
    PaletteStyleOption.EXPRESSIVE -> PaletteStyle.Expressive
    PaletteStyleOption.FIDELITY -> PaletteStyle.Fidelity
    PaletteStyleOption.MONOCHROME -> PaletteStyle.Monochrome
}
