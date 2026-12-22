package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.SparkTokens

/** the colors of every small phone in the introduction */
internal class SketchColors(
    val wallpaper: Color,
    val sheet: Color,
    val searchBar: Color,
    /** a menu row or notification, which stands off the wallpaper and the sheet */
    val card: Color,
    /** the stand in for text on a card */
    val line: Color,
    val dock: Color,
    val icons: List<Color>,
)

/** a phone [height] tall around the screen that follows, whose corners stay concentric with the frame's */
internal fun Modifier.phoneFrame(height: Dp, colors: SketchColors): Modifier = this
    .height(height)
    .aspectRatio(PHONE_ASPECT)
    .background(colors.searchBar, RoundedCornerShape((height * PHONE_ASPECT - FrameWidth * 2) * PHONE_CORNER + FrameWidth))
    .padding(FrameWidth)
    .clip(PhoneShape)

@Composable
internal fun sketchColors(): SketchColors {
    val scheme = MaterialTheme.colorScheme
    return SketchColors(
        wallpaper = scheme.secondaryContainer,
        sheet = scheme.surfaceContainerLow,
        searchBar = SparkTokens.MarkColor,
        card = SparkTokens.RowColor,
        line = scheme.outlineVariant,
        dock = scheme.primary,
        icons = listOf(scheme.primary, scheme.tertiary, scheme.secondary),
    )
}

/** a few favorites on home, with a sheet of every app rising until it covers them, as the real drawer does */
internal fun DrawScope.drawDrawerSketch(progress: Float, colors: SketchColors) {
    drawFavorites(colors)
    drawDock(colors)
    // nothing of the sheet peeks out while it is closed
    if (progress <= 0f) return
    val top = size.height * (1f - progress)
    val inset = size.width * BAR_INSET
    val barHeight = size.width * BAR_HEIGHT
    val corner = CornerRadius(size.width * PHONE_CORNER)
    drawRoundRect(colors.sheet, topLeft = Offset(0f, top), size = Size(size.width, size.height + corner.y), cornerRadius = corner)
    drawRoundRect(
        colors.searchBar,
        topLeft = Offset(inset, top + inset),
        size = Size(size.width - 2 * inset, barHeight),
        cornerRadius = CornerRadius(barHeight / 2f),
    )
    val cell = size.width / COLUMNS
    val firstRow = top + inset + barHeight + inset + cell / 2f
    val rowGap = (top + size.height - 2 * inset - cell * ICON_RADIUS - firstRow) / (DRAWER_ROWS - 1)
    for (row in 0 until DRAWER_ROWS) drawIconRow(colors, row, firstRow + rowGap * row)
}

private fun DrawScope.drawFavorites(colors: SketchColors) {
    val cell = size.width / COLUMNS
    FAVORITES.forEachIndexed { index, (row, column) ->
        drawCircle(
            color = colors.icons[index % colors.icons.size],
            radius = cell * ICON_RADIUS,
            center = Offset(cell * (column + 0.5f), size.height / ROWS * (row + 0.75f)),
        )
    }
}

internal fun DrawScope.drawIcons(colors: SketchColors, rows: IntRange, shift: Float, colorOffset: Int = 0) {
    for (row in rows) drawIconRow(colors, row, size.height / ROWS * (row + 0.75f), shift, colorOffset)
}

internal fun DrawScope.drawIconRow(colors: SketchColors, row: Int, y: Float, shift: Float = 0f, colorOffset: Int = 0) {
    val cell = size.width / COLUMNS
    repeat(COLUMNS) { column ->
        drawCircle(
            color = colors.icons[(row * 2 + column + colorOffset) % colors.icons.size],
            radius = cell * ICON_RADIUS,
            center = Offset(cell * (column + 0.5f) + shift, y),
        )
    }
}

internal fun DrawScope.drawDock(colors: SketchColors) {
    val cell = size.width / COLUMNS
    repeat(COLUMNS) { column ->
        drawCircle(colors.dock, radius = cell * ICON_RADIUS, center = Offset(cell * (column + 0.5f), size.height * 0.92f))
    }
}

internal const val COLUMNS = 4
internal const val ROWS = 7
internal const val ICON_RADIUS = 0.3f
private const val DRAWER_ROWS = 6

// row and column of each favorite, scattered so home reads as hand placed beside the drawer's full grid
private val FAVORITES = listOf(0 to 2, 1 to 0, 2 to 3, 3 to 1, 4 to 0, 4 to 3)
internal const val PHONE_ASPECT = 0.55f

// the real drawer's 56dp search bar and 16dp inset, as shares of a 412dp wide phone
internal const val BAR_HEIGHT = 56f / 412f
internal const val BAR_INSET = 16f / 412f

// concentric with the search bar, and shared by the phone so the open sheet fills its corners exactly
internal const val PHONE_CORNER = BAR_HEIGHT / 2f + BAR_INSET
internal val PhoneShape = GenericShape { size, _ ->
    addRoundRect(RoundRect(size.toRect(), CornerRadius(size.width * PHONE_CORNER)))
}

private val FrameWidth = 6.dp
