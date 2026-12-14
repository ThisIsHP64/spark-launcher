package dev.gearturner.sparklauncher.feature.workspace

import org.junit.Assert.assertEquals
import org.junit.Test

class IndicatorSpanTest {

    private fun assertSpan(position: Float, pageCount: Int, start: Float, end: Float) {
        val (s, e) = indicatorSpan(position, pageCount)
        assertEquals(start, s, 0.0001f)
        assertEquals(end, e, 0.0001f)
    }

    @Test
    fun restingOnAPageCoversOnlyThatDot() {
        assertSpan(0f, 3, start = 0f, end = 0f)
        assertSpan(1f, 3, start = 1f, end = 1f)
        assertSpan(2f, 3, start = 2f, end = 2f)
    }

    @Test
    fun halfwayCoversBothDots() {
        assertSpan(0.5f, 2, start = 0f, end = 1f)
        assertSpan(1.5f, 3, start = 1f, end = 2f)
    }

    @Test
    fun theLeadingEdgeMovesFirstThenTheTrailingEdge() {
        assertSpan(0.25f, 2, start = 0f, end = 0.5f)
        assertSpan(0.75f, 2, start = 0.5f, end = 1f)
        assertSpan(2.25f, 4, start = 2f, end = 2.5f)
    }

    @Test
    fun overscrollPastEitherEndIsClamped() {
        assertSpan(-0.3f, 3, start = 0f, end = 0f)
        assertSpan(2.4f, 3, start = 2f, end = 2f)
    }

    @Test
    fun aSinglePageHasNoTravel() {
        assertSpan(0f, 1, start = 0f, end = 0f)
    }
}
