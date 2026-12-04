package dev.gearturner.sparklauncher.core.ui

import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView

/** the display's top corner radii in pixels for the current rotation; zero on screens with square corners */
@Immutable
data class ScreenCorners(val topStart: Float, val topEnd: Float) {
    companion object {
        fun of(view: View): ScreenCorners {
            val display = view.display ?: return ScreenCorners(0f, 0f)
            val left = display.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
            val right = display.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius?.toFloat() ?: 0f
            // start and end swap sides in right to left layouts
            val rtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
            return if (rtl) ScreenCorners(right, left) else ScreenCorners(left, right)
        }
    }
}

/** the screen's corners, read again after a rotation or a fold moves them */
@Composable
fun rememberScreenCorners(): ScreenCorners {
    val view = LocalView.current
    return remember(view, LocalConfiguration.current) { ScreenCorners.of(view) }
}

// how many corner radii from the top of the screen a full width sheet's corners start flattening
private const val CORNER_MORPH_SPAN = 2f

/**
 * the top corners of a sheet that slides up from the bottom, [translationY] pixels from fully open.
 * a narrow sheet never touches the screen's corners, so it keeps [sheetCornerPx] throughout. a full
 * width sheet pressed against a square screen corner would leave wallpaper peeking through, so its
 * corners flatten into the screen's own as it reaches the top.
 */
fun sheetTopShape(narrow: Boolean, sheetCornerPx: Float, screenCorners: ScreenCorners, translationY: Float): Shape {
    if (narrow) return RoundedCornerShape(topStart = sheetCornerPx, topEnd = sheetCornerPx)
    val reach = (translationY / (sheetCornerPx * CORNER_MORPH_SPAN)).coerceIn(0f, 1f)
    return RoundedCornerShape(
        topStart = morph(screenCorners.topStart, sheetCornerPx, reach),
        topEnd = morph(screenCorners.topEnd, sheetCornerPx, reach),
    )
}

private fun morph(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction
