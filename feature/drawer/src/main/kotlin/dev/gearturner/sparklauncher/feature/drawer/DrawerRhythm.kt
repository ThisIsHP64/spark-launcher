package dev.gearturner.sparklauncher.feature.drawer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import dev.gearturner.sparklauncher.core.ui.TilePadding

/**
 * keeps the drawer's pieces [LauncherTokens.DrawerGap] apart where they can be seen. each piece keeps
 * some room of its own inside its edges, such as a row's half of the segment gap or an icon cell's
 * padding, so the spacer before a piece makes up only what the two neighbours leave short. one is made
 * per grid build, in order from the top, so it knows what the piece above left below itself.
 */
internal class DrawerRhythm {
    private var lastBottom: Dp? = null

    /**
     * places the spacer for a piece starting [top] inside its edge and ending [bottom] inside it, and
     * returns how many grid items that took, so callers can tell where later items land
     */
    fun LazyGridScope.piece(key: String, top: Dp, bottom: Dp): Int {
        val gap = drawerGapBefore(lastBottom, top)
        lastBottom = bottom
        if (gap <= 0.dp) return 0
        item(key = "gap_$key", span = { GridItemSpan(maxLineSpan) }, contentType = "gap") {
            Spacer(Modifier.height(gap))
        }
        return 1
    }

    fun LazyGridScope.rows(key: String): Int = piece(key, RowEdge, RowEdge)

    fun LazyGridScope.icons(key: String): Int = piece(key, IconCellEdge, IconCellEdge)
}

/**
 * the spacer that leaves [LauncherTokens.DrawerGap] between what is visible, given the room the piece
 * above keeps below itself ([above], null at the very top, where the bar or tabs already end flush)
 * and the room the next piece keeps above itself ([below])
 */
internal fun drawerGapBefore(above: Dp?, below: Dp): Dp =
    (LauncherTokens.DrawerGap - (above ?: 0.dp) - below).coerceAtLeast(0.dp)

// segmented rows carry half the segment gap above and below, so a group's rows sit the full gap apart
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val RowEdge: Dp = ListItemDefaults.SegmentedGap / 2

// an app cell's own padding plus the tile's, between the cell's edge and the icon or label
internal val IconCellEdge: Dp = DrawerCellPadding + TilePadding
