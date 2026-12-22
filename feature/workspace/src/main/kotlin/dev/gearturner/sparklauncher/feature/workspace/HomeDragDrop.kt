package dev.gearturner.sparklauncher.feature.workspace

import dev.gearturner.sparklauncher.core.design.LauncherTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.model.CellPlacement
import dev.gearturner.sparklauncher.core.model.DropTarget
import dev.gearturner.sparklauncher.core.model.GridFit
import dev.gearturner.sparklauncher.core.model.SUBGRID
import dev.gearturner.sparklauncher.core.model.fitGrid
import dev.gearturner.sparklauncher.core.ui.DragPayload
import dev.gearturner.sparklauncher.core.ui.DragSession
import kotlin.math.floor
import kotlin.math.roundToInt

/** what the finger is over during a drag */
internal sealed interface DropZone {
    /** [highlight] is the cell's rectangle in root coordinates, for the hover outline */
    data class Cell(val target: DropTarget, val highlight: Rect) : DropZone
    data object None : DropZone
}

/** what a release feels like under the finger: accepted, or handed back */
internal enum class DropFeedback { Confirm, Reject }

/** whether a drop took. a spot on the grid or dock takes the item; anywhere else sends it back where it came from */
internal fun dropFeedback(zone: DropZone): DropFeedback = when (zone) {
    is DropZone.Cell -> DropFeedback.Confirm
    DropZone.None -> DropFeedback.Reject
}

/**
 * where the home grid and dock sit on screen, refreshed on every layout. drag math reads
 * it directly instead of through compose state because it changes only when the layout does.
 */
@Stable
internal class HomeGeometry {
    var pagerBounds: Rect? = null
    /** the least side inset; wide screens get more from [fit] */
    var minInsetPx: Float = 0f
    var columns: Int = 1
    var rows: Int = 1
    var dockBounds: Rect? = null
    var dockSlots: Int = 0
    /** when on, drops snap to half cells instead of whole ones */
    var subgrid: Boolean = false
    /** the placement of an icon or folder covering a half cell spot on a page, so a drop over it can merge */
    var iconAt: (page: Int, x: Int, y: Int) -> CellPlacement? = { _, _, _ -> null }

    /** how the grid sits on a page, worked out the same way the page grid lays itself out */
    fun fit(): GridFit? = pagerBounds?.let { fitGrid(it.width, it.height, columns, rows, minInsetPx) }

    /** the empty band on each side of the grid */
    val gridPaddingPx: Float get() = fit()?.insetX ?: minInsetPx

    /** the size of a whole grid cell */
    fun cellWidthPx(): Float = fit()?.cellWidth ?: 0f

    fun cellHeightPx(): Float = fit()?.cellHeight ?: 0f

    /** placements are stored in half cells, so positions and spans are measured in these */
    fun unitWidthPx(): Float = cellWidthPx() / SUBGRID

    fun unitHeightPx(): Float = cellHeightPx() / SUBGRID

    /** how many half cells a drop or resize moves by: one with subgrid positioning, a whole cell without */
    fun snapStep(): Int = if (subgrid) 1 else SUBGRID

    /** the on screen rectangle of a placement on the visible page */
    fun rectOf(placement: CellPlacement): Rect? {
        val pager = pagerBounds ?: return null
        val left = pager.left + gridPaddingPx + placement.cellX * unitWidthPx()
        val top = pager.top + placement.cellY * unitHeightPx()
        return Rect(left, top, left + placement.spanX * unitWidthPx(), top + placement.spanY * unitHeightPx())
    }

    fun resolve(session: DragSession, page: Int): DropZone =
        resolve(session.fingerInRoot, session.fingerInRoot - session.grabOffset, page, session.payload)

    /**
     * single icons land under the finger; widgets land where their top left corner sits, so a
     * widget drops exactly where its lifted copy is drawn. an icon over another icon or folder
     * targets that item's exact spot, so merging works the same with or without subgrid positioning.
     */
    fun resolve(finger: Offset, itemTopLeft: Offset, page: Int, payload: DragPayload): DropZone {
        when (payload) {
            is DragPayload.NewWidget -> return resolveBlock(itemTopLeft, page, payload.spanX * SUBGRID, payload.spanY * SUBGRID)
            is DragPayload.Existing -> if (payload.isWidget) return resolveBlock(itemTopLeft, page, payload.spanX, payload.spanY)
            is DragPayload.NewApp -> Unit
        }
        dockBounds?.takeIf { it.contains(finger) && dockSlots > 0 }?.let { dock ->
            val slotWidth = dock.width / dockSlots
            val slot = floor((finger.x - dock.left) / slotWidth).toInt().coerceIn(0, dockSlots - 1)
            val rect = Rect(dock.left + slot * slotWidth, dock.top, dock.left + (slot + 1) * slotWidth, dock.bottom)
            return DropZone.Cell(DropTarget.Dock(slot), rect)
        }
        val pager = pagerBounds?.takeIf { it.contains(finger) } ?: return DropZone.None
        val unitWidth = unitWidthPx()
        val unitHeight = unitHeightPx()
        if (unitWidth <= 0f || unitHeight <= 0f) return DropZone.None
        val gridColumns = columns * SUBGRID
        val gridRows = rows * SUBGRID
        val fx = (finger.x - pager.left - gridPaddingPx) / unitWidth
        val fy = (finger.y - pager.top) / unitHeight
        if (fx < 0f || fy < 0f || fx >= gridColumns || fy >= gridRows) return DropZone.None
        // with half cells, only the middle of an icon merges, so its outer edges stay free for the
        // half spots right beside it
        val inset = if (subgrid) MERGE_INSET else 0f
        val spot = iconAt(page, floor(fx).toInt(), floor(fy).toInt())?.takeIf { p ->
            fx >= p.cellX + inset && fx < p.cellX + p.spanX - inset && fy >= p.cellY + inset && fy < p.cellY + p.spanY - inset
        }
            ?: if (subgrid) {
                // the icon is centered on the finger, then snapped to the nearest half cell
                CellPlacement(
                    page,
                    (fx - SUBGRID / 2f).roundToInt().coerceIn(0, gridColumns - SUBGRID),
                    (fy - SUBGRID / 2f).roundToInt().coerceIn(0, gridRows - SUBGRID),
                    SUBGRID,
                    SUBGRID,
                )
            } else {
                CellPlacement(page, floor(fx / SUBGRID).toInt() * SUBGRID, floor(fy / SUBGRID).toInt() * SUBGRID, SUBGRID, SUBGRID)
            }
        val rect = rectOf(spot) ?: return DropZone.None
        return DropZone.Cell(DropTarget.Desktop(page, spot.cellX, spot.cellY), rect)
    }

    private fun resolveBlock(topLeft: Offset, page: Int, spanX: Int, spanY: Int): DropZone {
        val pager = pagerBounds ?: return DropZone.None
        val unitWidth = unitWidthPx()
        val unitHeight = unitHeightPx()
        if (unitWidth <= 0f || unitHeight <= 0f) return DropZone.None
        val gridColumns = columns * SUBGRID
        val gridRows = rows * SUBGRID
        if (spanX > gridColumns || spanY > gridRows) return DropZone.None
        val step = snapStep()
        // rounding to the nearest snap line feels like snapping instead of jumping a cell early
        fun snap(offset: Float, unit: Float, room: Int): Int {
            val steps = (offset / (unit * step)).roundToInt()
            return (steps * step).coerceIn(0, (room / step) * step)
        }
        val x = snap(topLeft.x - pager.left - gridPaddingPx, unitWidth, gridColumns - spanX)
        val y = snap(topLeft.y - pager.top, unitHeight, gridRows - spanY)
        val rect = rectOf(CellPlacement(page, x, y, spanX, spanY)) ?: return DropZone.None
        return DropZone.Cell(DropTarget.Desktop(page, x, y), rect)
    }

    /** -1 near the left edge, 1 near the right, 0 elsewhere; used to flip pages mid drag */
    fun edgeDirection(finger: Offset, edgePx: Float): Int {
        val pager = pagerBounds ?: return 0
        if (finger.y !in pager.top..pager.bottom) return 0
        return when {
            finger.x < pager.left + edgePx -> -1
            finger.x > pager.right - edgePx -> 1
            else -> 0
        }
    }
}

/** how far in from each side of an icon, in half cells, a finger must be to merge with it */
private const val MERGE_INSET = 0.5f

/** a tint on the cell the dragged icon would land in, in the theme's accent so it shows on any wallpaper */
@Composable
internal fun DropHighlight(zone: DropZone, rootOrigin: Offset) {
    val cell = zone as? DropZone.Cell ?: return
    val density = LocalDensity.current
    val rect = cell.highlight.translate(-rootOrigin)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                .padding(4.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = LauncherTokens.DraggedStateAlpha), MaterialTheme.shapes.large),
        )
    }
}
