package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SparkGroupTest {

    @Test
    fun entriesKeepTheOrderTheyWereAddedIn() {
        val scope = SparkGroupScope()
        scope.entry(key = "first") {}
        scope.entry(key = "second") {}
        scope.entry(key = "third") {}
        assertEquals(listOf("first", "second", "third"), scope.entries.map { it.key })
    }

    @Test
    fun aRowLeftOutShrinksTheGroupSoTheLastRowStillGetsTheEndCorners() {
        fun build(withWorkTabs: Boolean) = SparkGroupScope().apply {
            entry(key = "labels") {}
            if (withWorkTabs) entry(key = "work tabs") {}
        }
        assertEquals(2, build(withWorkTabs = true).entries.size)
        assertEquals(1, build(withWorkTabs = false).entries.size)
    }

    @Test
    fun anEntryWithoutAKeyLeavesItUnsetSoTheGroupFallsBackToItsPosition() {
        val scope = SparkGroupScope()
        scope.entry {}
        assertNull(scope.entries.single().key)
    }

    private fun corners(index: Int, count: Int): List<CornerSize> {
        val shape = groupShapes(index, count, outer = 20.dp).shape as RoundedCornerShape
        return listOf(shape.topStart, shape.topEnd, shape.bottomStart, shape.bottomEnd)
    }

    @Test
    fun aLoneRowRoundsEveryCorner() {
        assertEquals(List(4) { CornerSize(20.dp) }, corners(0, 1))
    }

    @Test
    fun theFirstAndLastRowsRoundOnlyTheGroupsOuterEdge() {
        assertEquals(listOf(CornerSize(20.dp), CornerSize(20.dp), CornerSize(4.dp), CornerSize(4.dp)), corners(0, 3))
        assertEquals(List(4) { CornerSize(4.dp) }, corners(1, 3))
        assertEquals(listOf(CornerSize(4.dp), CornerSize(4.dp), CornerSize(20.dp), CornerSize(20.dp)), corners(2, 3))
    }

    @Test
    fun aRowKeepsItsShapeWhenPressedOrSelectedUnlessToldToMorph() {
        val fixed = groupShapes(1, 3, outer = 20.dp)
        assertEquals(fixed.shape, fixed.pressedShape)
        assertEquals(fixed.shape, fixed.selectedShape)
        val round = RoundedCornerShape(20.dp)
        val morphing = groupShapes(1, 3, outer = 20.dp, pressed = round, selected = round)
        assertNotEquals(morphing.shape, morphing.pressedShape)
        assertEquals(round, morphing.selectedShape)
    }

    @Test
    fun eachCornerChoiceHasItsOwnRadius() {
        assertEquals(listOf(20.dp, 16.dp, 28.dp), GroupCorners.entries.map(::outerCorner))
        assertEquals(listOf(72.dp, 56.dp), RowHeight.entries.map(::rowMinHeight))
    }
}
