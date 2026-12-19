package dev.gearturner.sparklauncher.feature.workspace

import androidx.compose.ui.geometry.Rect
import dev.gearturner.sparklauncher.core.model.DropTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class DropFeedbackTest {

    private val cell = DropZone.Cell(DropTarget.Desktop(page = 0, cellX = 1, cellY = 2), Rect.Zero)

    @Test
    fun aSpotOnTheGridAlwaysTakesTheItem() {
        assertEquals(DropFeedback.Confirm, dropFeedback(cell, placed = false, widget = true))
        assertEquals(DropFeedback.Confirm, dropFeedback(cell, placed = true, widget = false))
    }

    @Test
    fun removeTakesOnlySomethingAlreadyPlaced() {
        assertEquals(DropFeedback.Confirm, dropFeedback(DropZone.Remove, placed = true, widget = false))
        assertEquals(DropFeedback.Reject, dropFeedback(DropZone.Remove, placed = false, widget = false))
    }

    @Test
    fun uninstallTakesAppsButNotANewWidget() {
        assertEquals(DropFeedback.Confirm, dropFeedback(DropZone.Uninstall, placed = false, widget = false))
        assertEquals(DropFeedback.Reject, dropFeedback(DropZone.Uninstall, placed = false, widget = true))
    }

    @Test
    fun droppingNowhereHandsTheItemBack() {
        assertEquals(DropFeedback.Reject, dropFeedback(DropZone.None, placed = true, widget = false))
    }
}
