package dev.gearturner.sparklauncher.feature.workspace

import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
    data object Remove : DropZone
    data object Uninstall : DropZone
    data object None : DropZone
}

/** what a release feels like under the finger: accepted, or handed back */
internal enum class DropFeedback { Confirm, Reject }

/**
 * whether a drop took. a spot on the grid always takes the item; remove takes only something already
 * placed and uninstall only an app; anywhere else sends the item back where it came from.
 */
internal fun dropFeedback(zone: DropZone, placed: Boolean, widget: Boolean): DropFeedback = when (zone) {
    is DropZone.Cell -> DropFeedback.Confirm
    DropZone.Remove -> if (placed) DropFeedback.Confirm else DropFeedback.Reject
    DropZone.Uninstall -> if (widget) DropFeedback.Reject else DropFeedback.Confirm
    DropZone.None -> DropFeedback.Reject
}

/**
 * where the home grid, dock, and drop bar sit on screen, refreshed on every layout. drag math reads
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
    var removeBounds: Rect? = null
    var uninstallBounds: Rect? = null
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
        if (removeBounds?.contains(finger) == true && payload is DragPayload.Existing) return DropZone.Remove
        if (uninstallBounds?.contains(finger) == true && payload.canUninstall()) return DropZone.Uninstall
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

internal fun DragPayload.canUninstall(): Boolean = when (this) {
    is DragPayload.Existing -> canUninstall
    is DragPayload.NewApp -> canUninstall
    is DragPayload.NewWidget -> false
}

/**
 * the remove and uninstall targets while something is being dragged, drawn as quick settings style
 * tiles: tonal pills that morph to a squarer, error colored shape when the finger is over them. they
 * slide in from the top and back out, and the caller keeps the bar composed until [onGone] reports
 * the exit has finished.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DropBar(
    session: DragSession,
    visible: Boolean,
    hovered: DropZone,
    geometry: HomeGeometry,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    // the fade runs on an effects spring and the slide, being movement, on a spatial one
    val appear = remember { Animatable(0f) }
    val slide = remember { Animatable(0f) }
    val latestOnGone by rememberUpdatedState(onGone)
    LaunchedEffect(visible) {
        val target = if (visible) 1f else 0f
        coroutineScope {
            launch { appear.animateTo(target, motion.fastEffectsSpec()) }
            launch { slide.animateTo(target, motion.fastSpatialSpec()) }
        }
        if (!visible) latestOnGone()
    }
    val density = LocalDensity.current
    val halfGapPx = with(density) { TILE_GAP.toPx() / 2f }
    val slopPx = with(density) { TILE_HIT_SLOP.toPx() }
    val slidePx = with(density) { BAR_SLIDE.toPx() }
    val showRemove = session.payload is DragPayload.Existing
    val showUninstall = session.payload.canUninstall()
    if (!showRemove) geometry.removeBounds = null
    if (!showUninstall) geometry.uninstallBounds = null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = -slidePx * (1f - slide.value)
            }
            .statusBarsPadding()
            .padding(horizontal = BAR_SIDE_PADDING, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP, Alignment.CenterHorizontally),
    ) {
        // a lone tile takes the width of one of a pair, like a half width quick settings tile
        val tileModifier = if (showRemove && showUninstall) Modifier.weight(1f) else Modifier.fillMaxWidth(0.5f)
        if (showRemove) {
            DropBarTile(
                label = stringResource(R.string.workspace_remove),
                icon = Icons.Outlined.Close,
                active = hovered == DropZone.Remove,
                onBounds = { geometry.removeBounds = dropTargetHitRect(it, halfGapPx, slopPx) },
                modifier = tileModifier,
            )
        }
        if (showUninstall) {
            DropBarTile(
                label = stringResource(R.string.workspace_uninstall),
                icon = Icons.Outlined.Delete,
                active = hovered == DropZone.Uninstall,
                onBounds = { geometry.uninstallBounds = dropTargetHitRect(it, halfGapPx, slopPx) },
                modifier = tileModifier,
            )
        }
    }
}

/**
 * the area that counts as over a tile: from the top of the screen down past the tile, so a quick
 * flick upward still lands, and out to the middle of the gap beside it so there is no dead strip.
 */
internal fun dropTargetHitRect(tile: Rect, halfGapPx: Float, bottomSlopPx: Float): Rect =
    Rect(tile.left - halfGapPx, 0f, tile.right + halfGapPx, tile.bottom + bottomSlopPx)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DropBarTile(label: String, icon: ImageVector, active: Boolean, onBounds: (Rect) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(if (active) colors.error else colors.surfaceContainerHigh, motion.fastEffectsSpec(), label = "tile_container")
    val content by animateColorAsState(if (active) colors.onError else colors.onSurface, motion.fastEffectsSpec(), label = "tile_content")
    val iconPlate by animateColorAsState(
        if (active) colors.onError.copy(alpha = ACTIVE_ICON_PLATE_ALPHA) else colors.surfaceContainerHighest,
        motion.fastEffectsSpec(),
        label = "tile_icon_plate",
    )
    // the tile squares off when it is the target, the same shape change quick settings tiles make
    val corner by animateDpAsState(if (active) ACTIVE_CORNER else TILE_HEIGHT / 2, motion.fastSpatialSpec(), label = "tile_corner")
    val scale by animateFloatAsState(if (active) ACTIVE_TILE_SCALE else 1f, motion.fastSpatialSpec(), label = "tile_scale")
    Row(
        modifier = modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(TILE_HEIGHT)
            .background(container, RoundedCornerShape(corner))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ICON_PLATE_SIZE)
                .background(iconPlate, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            label,
            color = content,
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** how far in from each side of an icon, in half cells, a finger must be to merge with it */
private const val MERGE_INSET = 0.5f
private val TILE_HEIGHT = 64.dp
private val TILE_GAP = 8.dp
private val BAR_SIDE_PADDING = 16.dp
private val ICON_PLATE_SIZE = 40.dp
private val ACTIVE_CORNER = 20.dp
private val TILE_HIT_SLOP = 32.dp
private val BAR_SLIDE = 24.dp
private const val ACTIVE_TILE_SCALE = 1.04f
private const val ACTIVE_ICON_PLATE_ALPHA = 0.16f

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
