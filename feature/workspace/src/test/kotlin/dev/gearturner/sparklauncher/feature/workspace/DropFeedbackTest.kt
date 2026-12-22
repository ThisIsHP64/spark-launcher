package dev.gearturner.sparklauncher.feature.workspace

import androidx.compose.ui.geometry.Rect
import dev.gearturner.sparklauncher.core.model.DropTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class DropFeedbackTest {

    private val cell = DropZone.Cell(DropTarget.Desktop(page = 0, cellX = 1, cellY = 2), Rect.Zero)

    @Test
    fun aSpotOnTheGridAlwaysTakesTheItem() {
        assertEquals(DropFeedback.Confirm, dropFeedback(cell))
    }

    @Test
    fun droppingNowhereHandsTheItemBack() {
        assertEquals(DropFeedback.Reject, dropFeedback(DropZone.None))
    }
}
