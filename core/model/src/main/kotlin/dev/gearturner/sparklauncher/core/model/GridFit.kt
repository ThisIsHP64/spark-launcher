package dev.gearturner.sparklauncher.core.model

/**
 * how a home grid sits in the space it is given. [insetX] is the empty band on each side, and the
 * [gridWidth] between the bands is split evenly into cells.
 */
data class GridFit(val insetX: Float, val gridWidth: Float, val cellWidth: Float, val cellHeight: Float)

/**
 * cells wider than [MAX_CELL_ASPECT] times their height spread icons apart and stretch widgets,
 * which happens on tablets in landscape. there the cells are capped and the grid is centered; a
 * phone in portrait never reaches the cap, so it keeps its full width minus [minInset]. all sizes
 * share one unit, whichever the caller measures in.
 */
fun fitGrid(width: Float, height: Float, columns: Int, rows: Int, minInset: Float): GridFit {
    val safeColumns = columns.coerceAtLeast(1)
    val usable = (width - 2 * minInset).coerceAtLeast(0f)
    val cellHeight = height.coerceAtLeast(0f) / rows.coerceAtLeast(1)
    val cellWidth = minOf(usable / safeColumns, cellHeight * MAX_CELL_ASPECT)
    val insetX = minInset + (usable - cellWidth * safeColumns) / 2f
    return GridFit(insetX, cellWidth * safeColumns, cellWidth, cellHeight)
}

/** the widest a home cell may be relative to its height before the grid narrows and centers */
const val MAX_CELL_ASPECT = 1.4f

/**
 * a dock slot is never wider than a home cell, so on a wide screen the dock lines up under the
 * grid's columns and stays centered instead of spreading its icons across the whole width. with at
 * least as many slots as columns, the slots split the grid's width as they always have.
 */
fun dockSlotWidth(fit: GridFit, slots: Int): Float =
    if (slots <= 0) 0f else minOf(fit.gridWidth / slots, fit.cellWidth)
