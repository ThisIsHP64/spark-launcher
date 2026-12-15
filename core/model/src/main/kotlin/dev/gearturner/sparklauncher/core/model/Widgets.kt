package dev.gearturner.sparklauncher.core.model

import kotlin.math.ceil
import kotlinx.serialization.Serializable

/** the per widget choices nova users expect; stored as json so new options need no migration */
@Serializable
data class WidgetOptions(
    /** adds the standard inset around the widget; off lets it fill its cells edge to edge */
    val padding: Boolean = true,
    /** extra rounding clipped over the widget, in dp; 0 leaves the widget's own shape alone */
    val cornerRadiusDp: Int = 0,
    /** fades the whole widget, from 30 to 100 percent */
    val opacityPercent: Int = 100,
    val allowOverlap: Boolean = false,
    /** lets the user resize past the limits the provider declares, like nova's resize any widget */
    val ignoreSizeLimits: Boolean = false,
) {
    fun sanitized(): WidgetOptions = copy(
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, MAX_CORNER_RADIUS_DP),
        opacityPercent = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, 100),
    )

    companion object {
        const val MAX_CORNER_RADIUS_DP = 40
        const val MIN_OPACITY_PERCENT = 30
    }
}

/**
 * the sizing facts a provider declares, already converted to dp. zero means "not declared" for
 * the optional fields, matching how the platform reports them.
 */
data class WidgetSizeSpec(
    val minWidthDp: Float,
    val minHeightDp: Float,
    val minResizeWidthDp: Float = 0f,
    val minResizeHeightDp: Float = 0f,
    val maxResizeWidthDp: Float = 0f,
    val maxResizeHeightDp: Float = 0f,
    val targetCellWidth: Int = 0,
    val targetCellHeight: Int = 0,
    val resizableHorizontally: Boolean = true,
    val resizableVertically: Boolean = true,
)

data class Span(val x: Int, val y: Int)

/** the inset left on each side of a widget when its padding option is on, in dp */
const val WIDGET_INSET_DP = 8f

/** how many cells a dp length needs; a sliver of tolerance stops 179.9dp in 90dp cells becoming 3 */
private fun cellsFor(lengthDp: Float, cellDp: Float): Int =
    if (lengthDp <= 0f || cellDp <= 0f) 1 else ceil(lengthDp / cellDp - SPAN_TOLERANCE).toInt().coerceAtLeast(1)

/**
 * cells needed so the widget still gets its declared minimum after the inset on both sides is
 * taken away, which is how launcher3 counts too. zero stays zero so an undeclared size is 1 cell.
 */
private fun cellsForContent(lengthDp: Float, cellDp: Float, insetDp: Float): Int =
    cellsFor(if (lengthDp <= 0f) 0f else lengthDp + 2 * insetDp, cellDp)

/**
 * the row height a provider's minimum height is measured against. providers size for the roughly
 * square cells of stock launchers, so a tall home cell must not let a two row widget fit in one.
 */
private fun referenceRowDp(cellWidthDp: Float, cellHeightDp: Float): Float =
    if (cellWidthDp > 0f) minOf(cellWidthDp, cellHeightDp) else cellHeightDp

/** the size a widget is placed at, preferring the provider's own target cells when it gives them */
fun defaultSpan(
    spec: WidgetSizeSpec,
    cellWidthDp: Float,
    cellHeightDp: Float,
    columns: Int,
    rows: Int,
    insetDp: Float = WIDGET_INSET_DP,
): Span {
    val rowDp = referenceRowDp(cellWidthDp, cellHeightDp)
    val x = if (spec.targetCellWidth > 0) spec.targetCellWidth else cellsForContent(spec.minWidthDp, cellWidthDp, insetDp)
    val y = if (spec.targetCellHeight > 0) spec.targetCellHeight else cellsForContent(spec.minHeightDp, rowDp, insetDp)
    return Span(x.coerceIn(1, columns), y.coerceIn(1, rows))
}

/**
 * the allowed resize range. with [freeResize] the user may shrink below what the provider asks
 * for and grow past its maximum, which is nova's "resize any widget" behavior. minimums use the
 * same inset and row rules as [defaultSpan]; a widget already smaller than that keeps its size as
 * a valid choice, so turning a limit back on never forces it to jump.
 */
fun resizeLimits(
    spec: WidgetSizeSpec,
    current: Span,
    cellWidthDp: Float,
    cellHeightDp: Float,
    columns: Int,
    rows: Int,
    freeResize: Boolean,
    insetDp: Float = WIDGET_INSET_DP,
): Pair<Span, Span> {
    if (freeResize) return Span(1, 1) to Span(columns, rows)
    val rowDp = referenceRowDp(cellWidthDp, cellHeightDp)
    val minX = if (!spec.resizableHorizontally) {
        current.x
    } else {
        minOf(cellsForContent(spec.minResizeWidthDp.takeIf { it > 0f } ?: spec.minWidthDp, cellWidthDp, insetDp), current.x)
    }
    val minY = if (!spec.resizableVertically) {
        current.y
    } else {
        minOf(cellsForContent(spec.minResizeHeightDp.takeIf { it > 0f } ?: spec.minHeightDp, rowDp, insetDp), current.y)
    }
    val maxX = when {
        !spec.resizableHorizontally -> current.x
        spec.maxResizeWidthDp > 0f -> cellsFor(spec.maxResizeWidthDp, cellWidthDp)
        else -> columns
    }
    val maxY = when {
        !spec.resizableVertically -> current.y
        spec.maxResizeHeightDp > 0f -> cellsFor(spec.maxResizeHeightDp, cellHeightDp)
        else -> rows
    }
    val min = Span(minX.coerceIn(1, columns), minY.coerceIn(1, rows))
    val max = Span(maxX.coerceIn(min.x, columns), maxY.coerceIn(min.y, rows))
    return min to max
}

/** checks a resize against the grid edges and every other item, honoring overlap on either side */
fun canResize(items: List<WorkspaceItem>, itemId: Long, placement: CellPlacement, columns: Int, rows: Int): Boolean {
    val item = items.firstOrNull { it.id == itemId } ?: return false
    if (item.container != Container.Desktop) return false
    if (placement.cellX + placement.spanX > columns || placement.cellY + placement.spanY > rows) return false
    if (item.overlaps) return true
    return items.none { other ->
        other.id != itemId && other.container == Container.Desktop && !other.overlaps &&
            other.placement.page == placement.page && other.placement.intersects(placement)
    }
}

internal fun CellPlacement.intersects(other: CellPlacement): Boolean =
    cellX < other.cellX + other.spanX && other.cellX < cellX + spanX &&
        cellY < other.cellY + other.spanY && other.cellY < cellY + spanY

private const val SPAN_TOLERANCE = 0.05f
