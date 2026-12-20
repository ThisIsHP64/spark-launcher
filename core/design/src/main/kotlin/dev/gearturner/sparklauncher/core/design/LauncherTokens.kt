package dev.gearturner.sparklauncher.core.design

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.hct.Hct

/**
 * the values of spark's design language on the launcher's own surfaces: home, folders, the drawer,
 * and the sheets over them. these follow material 3 expressive unless noted, as the settings
 * values in [SparkTokens] follow the picks in [DesignChoices].
 */
object LauncherTokens {
    /** how much of the theme's scrim color dims what lies under a folder or sheet; compose's default */
    const val ScrimAlpha: Float = 0.32f

    /** the opacity of a highlight under something being dragged; material's dragged state layer */
    const val DraggedStateAlpha: Float = 0.16f

    /**
     * what stands in for an icon or widget that is loading or missing, on home, in the drawer, and in
     * the widget picker; the same neutral as a folder's plate, so a gap reads as part of the launcher
     */
    val PlaceholderColor: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHighest

    /** the color an app of a paused work profile keeps: none, so it reads as asleep; pixel launcher */
    const val PausedIconSaturation: Float = 0f

    /** how opaque a paused app's icon and label stay, still legible on any wallpaper */
    const val PausedAlpha: Float = 0.6f

    /** the side inset of everything spanning the drawer: the search bar, the profile tabs, and the rows under them */
    val DrawerInset: Dp = 16.dp

    /** the visible space between the drawer's pieces from top to bottom, the same as its side inset so the edges match */
    val DrawerGap: Dp = 16.dp

    /** the visible space from a search section's heading to its first row, tighter so the heading reads as part of it */
    val DrawerHeadingGap: Dp = 8.dp

    /** a notification count badge is never shorter than this, so its number stays readable on small icons */
    val NotificationCountMinHeight: Dp = 20.dp

    /** the room either side of a count's number inside its pill */
    val NotificationCountPadding: Dp = 5.dp

    /**
     * a count's number, larger than labelSmall's 11sp so it reads at a glance on the icon; the pill
     * keeps labelSmall's line height, which this fits inside
     */
    val NotificationCountTextSize: TextUnit = 13.sp

    /**
     * how long a long press menu waits for its app's shortcuts before opening without them. waiting
     * means the menu is placed once at its full size, instead of growing and jumping as they arrive.
     */
    const val MenuShortcutWaitMs: Long = 150L

    /**
     * the least room a menu too tall for the screen is squeezed into, scrolling the rest. with less
     * room on both sides of its item than this, it covers the item instead of becoming a sliver.
     */
    val MenuMinScrollHeight: Dp = 96.dp

    /** how small the fast scroller's bubble starts as it grows in, and shrinks to as it goes */
    const val FastScrollerBubbleEnterScale: Float = 0.8f

    /** the drawer fast scroller's letter bubble, the size of a large icon button so the letter reads at a glance */
    val FastScrollerBubbleSize: Dp = 56.dp

    /** the space between the bubble and the letter strip beside it */
    val FastScrollerBubbleGap: Dp = 8.dp

    /** the fast scroller's position thumb, thin enough to sit inside the drawer inset */
    val FastScrollerThumbWidth: Dp = 4.dp
    val FastScrollerThumbHeight: Dp = 48.dp

    /** how long the thumb stays after the list stops moving */
    const val FastScrollerFadeDelayMs: Long = 1000L

    /**
     * the drawer's rows, for search results and profile controls, colored like the profile tabs above
     * them: the tabs' track as the row and their highlight for the row the go key opens
     */
    @Composable
    fun drawerRowColors(): ListItemColors {
        val scheme = MaterialTheme.colorScheme
        return ListItemDefaults.segmentedColors(
            containerColor = scheme.surfaceContainerHighest,
            selectedContainerColor = scheme.primaryContainer,
            selectedContentColor = scheme.onPrimaryContainer,
            selectedSupportingContentColor = scheme.onPrimaryContainer,
        )
    }

    /** how far the top hit's halo reaches past its icon on every side */
    val TopHitHaloSpread: Dp = 6.dp

    /** the halo behind the app the keyboard's go key opens, the same role as the profile tabs' highlight */
    val TopHitHaloColor: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

    /** how far an icon grows while a finger rests on it, before its menu opens; pixel launcher */
    const val IconPressScale: Float = 1.08f

    /** the wallpaper blur behind an open drawer; the notification shade's 89px at density 420 */
    val DrawerWallpaperBlur: Dp = 34.dp

    /** the blur over home's icons and widgets behind an open drawer, matching the wallpaper's */
    val DrawerHomeBlur: Dp = 34.dp

    /** how many times faster than the drawer's travel its sheet turns fully opaque */
    const val DrawerOpenFade: Float = 2f

    /** the drawer tint's tone and opacity in dark mode, a near black neutral, tuned by eye */
    const val DrawerTintToneDark: Double = 2.0
    const val DrawerTintAlphaDark: Float = 0.66f

    /** the drawer tint's tone and opacity in light mode, a near white neutral, tuned by eye */
    const val DrawerTintToneLight: Double = 98.0
    const val DrawerTintAlphaLight: Float = 0.5f

    /**
     * the drawer's tint over the blurred wallpaper: one layer of the theme's neutral, pushed to a
     * near black or near white tone so the wallpaper's own hue carries the color
     */
    fun drawerTint(neutral: Color, dark: Boolean): Color =
        if (dark) {
            neutral.atTone(DrawerTintToneDark).copy(alpha = DrawerTintAlphaDark)
        } else {
            neutral.atTone(DrawerTintToneLight).copy(alpha = DrawerTintAlphaLight)
        }

    /**
     * the drawer sheet's color: [drawerTint] over the blur. where the system has cross window blur
     * off, as in battery saver, a tint would show a sharp wallpaper behind the apps, so the sheet
     * turns opaque instead.
     */
    @Composable
    fun drawerSheetColor(blurAvailable: Boolean): Color {
        val scheme = MaterialTheme.colorScheme
        if (!blurAvailable) return scheme.surfaceContainerLow
        val neutral = scheme.surfaceContainerHighest
        val dark = scheme.surface.luminance() < 0.5f
        return remember(neutral, dark) { drawerTint(neutral, dark) }
    }

    // keeps the color's hue and chroma, as the system's palettes do across their tones
    private fun Color.atTone(tone: Double): Color = Color(Hct.fromInt(toArgb()).withTone(tone).toInt())
}
