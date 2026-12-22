package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

/**
 * the practice phone's screen. [effect] is how far open the thing the gesture opens is, [held] how
 * much the pressed app has grown, [carry] how far it has been dragged from its spot, and [reset] how
 * far a finished folder has faded back into its two apps.
 */
internal fun DrawScope.drawPractice(
    lesson: Lesson,
    colors: SketchColors,
    map: PracticeMap,
    effect: Float,
    held: Float,
    carry: Offset,
    reset: Float,
) {
    drawRect(colors.wallpaper)
    when (lesson) {
        Lesson.OPEN_DRAWER -> drawDrawerSketch(effect.coerceAtMost(1f), colors)
        Lesson.OPEN_SEARCH -> {
            drawIcons(colors, rows = 0..4, shift = 0f)
            drawDock(colors)
            drawSearch(effect.coerceAtMost(1f), colors)
        }
        Lesson.NOTIFICATIONS -> {
            drawHome(colors)
            drawShade(effect.coerceAtMost(1f), colors)
        }
        Lesson.APP_MENU -> {
            drawHome(colors, except = map.app)
            drawApp(colors, map.app, grown = maxOf(held, effect.coerceAtMost(1f)))
            val icon = size.width / COLUMNS * ICON_RADIUS
            // above the app and lined up with its leading edge, where spark opens the real one
            drawMenu(colors, Offset(map.app.x - icon, map.app.y - icon * 1.5f), rows = 4, anchorBelow = true, open = effect)
        }
        Lesson.FOLDER -> drawFolderScene(colors, map, effect, held, carry, reset)
        Lesson.HOME_MENU -> {
            drawHome(colors)
            drawMenu(colors, Offset(size.width * 0.2f, map.emptySpot.y - size.height * 0.1f), rows = 4, anchorBelow = false, open = effect)
        }
    }
}

/** two rows of favorites over the dock, leaving the top bare */
internal fun DrawScope.drawHome(colors: SketchColors, except: Offset? = null, alsoExcept: Offset? = null) {
    val map = PracticeMap(size)
    for (row in PracticeMap.MATE_ROW..PracticeMap.APP_ROW) {
        repeat(COLUMNS) { column ->
            val spot = map.icon(row, column)
            if (spot != except && spot != alsoExcept) {
                drawCircle(colors.icons[(row * 2 + column) % colors.icons.size], size.width / COLUMNS * ICON_RADIUS, spot)
            }
        }
    }
    drawDock(colors)
}

/** the app to hold: ringed so it is easy to find, and larger while a finger is on it */
private fun DrawScope.drawApp(colors: SketchColors, at: Offset, grown: Float, ring: Float = 1f - grown.coerceIn(0f, 1f)) {
    val radius = size.width / COLUMNS * ICON_RADIUS
    if (ring > 0f) drawCircle(colors.dock, radius * RING_SIZE, at, alpha = ring, style = Stroke(2.dp.toPx()))
    drawCircle(colors.dock, radius * (1f + 0.15f * grown), at)
}

private fun DrawScope.drawFolderScene(colors: SketchColors, map: PracticeMap, effect: Float, held: Float, carry: Offset, reset: Float) {
    val radius = size.width / COLUMNS * ICON_RADIUS
    val merged = effect.coerceIn(0f, 1f)
    drawHome(colors, except = map.app, alsoExcept = map.folderMate)
    // the plate grows behind the app underneath, then both apps settle into it as a preview
    if (effect > 0f) drawCircle(colors.card, radius * 1.25f * effect, map.folderMate, alpha = 1f - reset)
    val mateSlot = map.folderMate + Offset(radius * 0.45f, 0f)
    val appSlot = map.folderMate - Offset(radius * 0.45f, 0f)
    drawCircle(colors.icons[1], radius * (1f - 0.62f * merged), lerp(map.folderMate, mateSlot, merged), alpha = 1f - reset)
    val dragged = lerp(map.app + carry, appSlot, merged)
    val size = radius * (1f + 0.15f * held.coerceAtLeast(0f))
    if (merged == 0f) {
        drawApp(colors, dragged, grown = held)
    } else {
        drawCircle(colors.dock, size + (radius * 0.38f - size) * merged, dragged, alpha = 1f - reset)
    }
    if (reset > 0f) {
        drawCircle(colors.icons[1], radius, map.folderMate, alpha = reset)
        drawCircle(colors.dock, radius, map.app, alpha = reset)
        drawCircle(colors.dock, radius * RING_SIZE, map.app, alpha = reset, style = Stroke(2.dp.toPx()))
    }
}

/** search over home: the field at the top of the sheet and the keyboard it brings up */
private fun DrawScope.drawSearch(progress: Float, colors: SketchColors) {
    if (progress <= 0f) return
    val top = size.height * (1f - progress)
    val inset = size.width * BAR_INSET
    val corner = CornerRadius(size.width * PHONE_CORNER)
    drawRoundRect(colors.sheet, Offset(0f, top), Size(size.width, size.height + corner.y), corner)
    val bar = size.width * BAR_HEIGHT
    drawRoundRect(colors.searchBar, Offset(inset, top + inset), Size(size.width - 2 * inset, bar), CornerRadius(bar / 2f))
    // the caret, since the field is ready to type in
    drawRoundRect(colors.dock, Offset(inset + bar * 0.5f, top + inset + bar * 0.25f), Size(1.5.dp.toPx(), bar * 0.5f))
    val keyboard = size.height * 0.36f
    val keysTop = top + size.height - keyboard
    val gap = size.width * 0.02f
    repeat(KEY_ROWS) { row ->
        // the last row is the space bar with a key at each side
        val widths = if (row == KEY_ROWS - 1) listOf(2f, 5f, 2f) else List(9 - row) { 1f }
        val unit = (size.width - 2 * inset) / 9f
        var x = (size.width - widths.sum() * unit) / 2f
        val keyHeight = keyboard / (KEY_ROWS + 1)
        widths.forEach { width ->
            drawRoundRect(
                colors.searchBar,
                Offset(x + gap / 2f, keysTop + row * (keyHeight + gap)),
                Size(width * unit - gap, keyHeight),
                CornerRadius(gap * 1.5f),
            )
            x += width * unit
        }
    }
}

/** the notification shade coming down: a few quick settings, then notifications */
private fun DrawScope.drawShade(progress: Float, colors: SketchColors) {
    if (progress <= 0f) return
    val height = size.height * 0.72f
    val top = height * (progress - 1f)
    val inset = size.width * 0.06f
    val corner = CornerRadius(size.width * PHONE_CORNER)
    drawRoundRect(colors.sheet, Offset(0f, top - corner.y), Size(size.width, height + corner.y), corner)
    val tile = Size((size.width - 3 * inset) / 2f, size.height * 0.075f)
    repeat(4) { index ->
        val at = Offset(inset + (index % 2) * (tile.width + inset), top + size.height * 0.06f + (index / 2) * (tile.height + inset * 0.6f))
        drawRoundRect(if (index % 3 == 0) colors.dock else colors.searchBar, at, tile, CornerRadius(tile.height / 2f))
    }
    val card = Size(size.width - 2 * inset, size.height * 0.105f)
    val cardsTop = top + size.height * 0.29f
    drawRows(colors, Offset(inset, cardsTop), card, rows = 3)
}

/** a long press menu of [rows] tiles growing out of its anchor, which is its bottom or top start corner */
private fun DrawScope.drawMenu(colors: SketchColors, anchor: Offset, rows: Int, anchorBelow: Boolean, open: Float) {
    if (open <= 0f) return
    val row = Size(size.width * 0.6f, size.height * 0.08f)
    val height = rows * row.height + (rows - 1) * TileGap.toPx()
    val topLeft = if (anchorBelow) anchor - Offset(0f, height) else anchor
    withTransform({ scale(0.6f + 0.4f * open, 0.6f + 0.4f * open, pivot = anchor) }) {
        // backs the gaps between tiles, so the icons behind do not glint through them
        val backing = CornerRadius(row.height * 0.4f)
        drawRoundRect(colors.sheet, topLeft, Size(row.width, height), backing, alpha = open.coerceAtMost(1f))
        drawRows(colors, topLeft, row, rows, alpha = open.coerceAtMost(1f))
    }
}

/** stacked tiles like spark's own: rounder where the stack ends, tight where two tiles meet */
private fun DrawScope.drawRows(colors: SketchColors, topLeft: Offset, row: Size, rows: Int, alpha: Float = 1f) {
    val outer = CornerRadius(row.height * 0.4f)
    val inner = CornerRadius(row.height * 0.1f)
    repeat(rows) { index ->
        val y = topLeft.y + index * (row.height + TileGap.toPx())
        val upper = if (index == 0) outer else inner
        val lower = if (index == rows - 1) outer else inner
        val tile = Path().apply {
            addRoundRect(RoundRect(topLeft.x, y, topLeft.x + row.width, y + row.height, upper, upper, lower, lower))
        }
        drawPath(tile, colors.card, alpha = alpha)
        val dot = row.height * 0.22f
        val middle = y + row.height / 2f
        drawCircle(colors.icons[index % colors.icons.size], dot, Offset(topLeft.x + row.height * 0.55f, middle), alpha = alpha)
        val line = Size(row.width * (0.6f - 0.1f * (index % 3)), row.height * 0.16f)
        drawRoundRect(
            colors.line,
            Offset(topLeft.x + row.height * 1.05f, middle - line.height / 2f),
            line,
            CornerRadius(line.height / 2f),
            alpha = alpha,
        )
    }
}

/** the finger showing the gesture, with a ring closing around it while it holds */
internal fun DrawScope.drawGhost(at: Offset, frame: DemoFrame, color: Color) {
    val radius = size.width * 0.075f
    drawCircle(color, radius, at, alpha = 0.35f * frame.finger)
    drawCircle(color, radius, at, alpha = 0.7f * frame.finger, style = Stroke(2.dp.toPx()))
    if (frame.hold > 0f && frame.hold < 1f) {
        val ring = radius * 1.6f
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * frame.hold,
            useCenter = false,
            topLeft = at - Offset(ring, ring),
            size = Size(ring * 2f, ring * 2f),
            alpha = 0.7f * frame.finger,
            style = Stroke(3.dp.toPx()),
        )
    }
}

private const val KEY_ROWS = 4

/** the ring around the app to hold, beside the app's own radius */
private const val RING_SIZE = 1.35f
private val TileGap = 1.5.dp
