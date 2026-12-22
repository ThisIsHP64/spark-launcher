package dev.gearturner.sparklauncher.core.ui

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** a 1000 by 2000 window, a 400 by 300 menu, 10 pixel margins, and a 5 pixel gap */
class MenuPlacementTest {

    /** [menuSpot]'s position alone */
    private fun menuPosition(
        anchor: IntRect,
        area: IntRect,
        content: IntSize,
        marginPx: Int,
        gapPx: Int,
        rtl: Boolean = false,
        minScrollPx: Int = 0,
    ): IntOffset = menuSpot(anchor, area, content, marginPx, gapPx, minScrollPx, rtl).offset

    private val window = IntRect(0, 0, 1000, 2000)
    private val menu = IntSize(400, 300)

    private fun place(anchor: IntRect, content: IntSize = menu, rtl: Boolean = false) =
        menuPosition(anchor, window, content, marginPx = 10, gapPx = 5, rtl = rtl)

    private fun IntOffset.rect(content: IntSize = menu) = IntRect(x, y, x + content.width, y + content.height)

    @Test
    fun opensAboveTheItemLinedUpWithItsLeftEdge() {
        assertEquals(IntOffset(100, 695), place(IntRect(100, 1000, 300, 1250)))
    }

    @Test
    fun anItemOnTheRightEdgeGetsAMenuLinedUpWithItsRightEdgeThatDoesNotCoverIt() {
        val item = IntRect(760, 1000, 990, 1250)
        val position = place(item)
        assertEquals(IntOffset(590, 695), position)
        assertFalse(position.rect().overlaps(item))
    }

    @Test
    fun opensBesideAnItemOnTheRightWhenThereIsNoRoomAbove() {
        // the menu sits to the item's left, level with its top, without covering it
        val item = IntRect(760, 100, 990, 350)
        val position = place(item)
        assertEquals(IntOffset(355, 100), position)
        assertFalse(position.rect().overlaps(item))
    }

    @Test
    fun opensBesideAnItemOnTheLeftOnItsRightSide() {
        assertEquals(IntOffset(305, 100), place(IntRect(10, 100, 300, 350)))
    }

    @Test
    fun opensBelowWhenThereIsNoRoomAboveOrBeside() {
        val wide = IntSize(600, 300)
        assertEquals(IntOffset(300, 255), place(IntRect(300, 0, 500, 250), wide))
    }

    @Test
    fun aMenuTooTallForTheRoomAboveOpensBesideAndStaysOnScreen() {
        val tall = IntSize(400, 1500)
        val item = IntRect(100, 1000, 300, 1200)
        val position = place(item, tall)
        assertEquals(IntOffset(305, 490), position)
        assertFalse(position.rect(tall).overlaps(item))
    }

    @Test
    fun aMenuWiderThanTheRoomLeftIsSlidOnScreen() {
        val wide = IntSize(900, 300)
        assertEquals(IntOffset(90, 695), place(IntRect(500, 1000, 700, 1250), wide))
    }

    @Test
    fun theStatusAndNavigationBarsAreKeptClear() {
        // a frame from 150 to 1850, as on a phone drawn edge to edge
        val frame = IntRect(0, 150, 1000, 1850)
        val nearTop = menuPosition(IntRect(100, 400, 300, 650), frame, IntSize(900, 300), marginPx = 10, gapPx = 5)
        assertEquals(655, nearTop.y)
        val nearBottom = menuPosition(IntRect(100, 1500, 300, 1750), frame, menu, marginPx = 10, gapPx = 5)
        assertEquals(1195, nearBottom.y)
    }

    @Test
    fun rightToLeftLinesUpWithTheRightEdgeFirst() {
        assertEquals(IntOffset(200, 695), place(IntRect(300, 1000, 600, 1250), rtl = true))
    }

    private fun spot(anchor: IntRect, content: IntSize, minScroll: Int = 100) =
        menuSpot(anchor, window, content, marginPx = 10, gapPx = 5, minScrollPx = minScroll)

    @Test
    fun aMenuThatFitsNowhereFillsTheRoomierSideAndScrollsWithoutCoveringTheItem() {
        // 1200 tall and as wide as the screen allows, beside an item in the middle of the page
        val tall = IntSize(980, 1200)
        val lowItem = IntRect(300, 1100, 500, 1300)
        val above = spot(lowItem, tall)
        assertEquals(MenuSpot(IntOffset(10, 10), 1085), above)
        assertFalse(IntRect(above.offset, IntSize(tall.width, above.height)).overlaps(lowItem))

        val highItem = IntRect(300, 700, 500, 900)
        val below = spot(highItem, tall)
        assertEquals(MenuSpot(IntOffset(10, 905), 1085), below)
        assertFalse(IntRect(below.offset, IntSize(tall.width, below.height)).overlaps(highItem))
    }

    @Test
    fun aMenuThatFitsKeepsItsFullHeight() {
        assertEquals(300, spot(IntRect(100, 1000, 300, 1250), menu).height)
    }

    @Test
    fun anItemFillingTheScreenLeavesTooLittleRoomSoTheMenuCoversItInstead() {
        // only 50 pixels free above and below, under the 100 pixel minimum
        val huge = IntRect(0, 65, 1000, 1925)
        val result = spot(huge, IntSize(980, 300))
        assertEquals(300, result.height)
        assertEquals(1690, result.offset.y)
    }

    @Test
    fun aMenuTallerThanTheScreenBesideItsItemIsCappedToTheScreen() {
        val huge = IntSize(400, 2400)
        val result = spot(IntRect(10, 100, 300, 350), huge)
        assertEquals(MenuSpot(IntOffset(305, 10), 1980), result)
    }

    @Test
    fun theItemIsNarrowedToItsIconsTopButNeverPastItsOwnEdges() {
        val cell = IntRect(0, 100, 200, 400)
        assertEquals(IntRect(0, 180, 200, 400), itemArea(cell, iconTop = 180))
        assertEquals(cell, itemArea(cell, iconTop = null))
        assertEquals(IntRect(0, 100, 200, 400), itemArea(cell, iconTop = 20))
        assertEquals(IntRect(0, 400, 200, 400), itemArea(cell, iconTop = 900))
    }
}
