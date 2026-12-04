package dev.gearturner.sparklauncher.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GridFitTest {

    private val delta = 0.001f

    @Test
    fun aPhoneInPortraitKeepsItsFullWidth() {
        // a 412dp wide phone with about 700dp left for a 4 by 5 grid
        val fit = fitGrid(width = 412f, height = 700f, columns = 4, rows = 5, minInset = 8f)
        assertEquals(8f, fit.insetX, delta)
        assertEquals(99f, fit.cellWidth, delta)
        assertEquals(396f, fit.gridWidth, delta)
        assertEquals(140f, fit.cellHeight, delta)
    }

    @Test
    fun aTabletInLandscapeCapsCellsAndCentersTheGrid() {
        val fit = fitGrid(width = 1280f, height = 620f, columns = 6, rows = 5, minInset = 8f)
        assertEquals(124f * MAX_CELL_ASPECT, fit.cellWidth, delta)
        assertEquals(fit.cellWidth * 6, fit.gridWidth, delta)
        // the two side bands and the grid add back up to the full width
        assertEquals(1280f, fit.insetX * 2 + fit.gridWidth, delta)
        assertEquals(true, fit.insetX > 8f)
    }

    @Test
    fun anEmptyOrDegenerateSpaceNeverGoesNegative() {
        val fit = fitGrid(width = 10f, height = 0f, columns = 0, rows = 0, minInset = 8f)
        assertEquals(0f, fit.cellWidth, delta)
        assertEquals(0f, fit.cellHeight, delta)
        assertEquals(true, fit.insetX >= 0f)
    }

    @Test
    fun dockSlotsSplitTheGridWhenThereAreAtLeastAsManyAsColumns() {
        val fit = fitGrid(width = 412f, height = 700f, columns = 4, rows = 5, minInset = 8f)
        assertEquals(99f, dockSlotWidth(fit, 4), delta)
        assertEquals(396f / 5, dockSlotWidth(fit, 5), delta)
    }

    @Test
    fun fewerDockSlotsThanColumnsLineUpUnderTheCells() {
        val fit = fitGrid(width = 800f, height = 1100f, columns = 6, rows = 5, minInset = 8f)
        assertEquals(fit.cellWidth, dockSlotWidth(fit, 4), delta)
        assertEquals(0f, dockSlotWidth(fit, 0), delta)
    }
}
