package dev.gearturner.sparklauncher.feature.drawer

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileHighlightTest {

    private fun assertCoverage(progress: Float, personal: Float, work: Float) {
        val (p, w) = profileHighlight(progress)
        assertEquals(personal, p, 0.0001f)
        assertEquals(work, w, 0.0001f)
    }

    @Test
    fun restingOnATabCoversOnlyThatTab() {
        assertCoverage(0f, personal = 1f, work = 0f)
        assertCoverage(1f, personal = 0f, work = 1f)
    }

    @Test
    fun halfwayCoversBothTabs() {
        assertCoverage(0.5f, personal = 1f, work = 1f)
    }

    @Test
    fun theLeadingEdgeMovesFirstThenTheTrailingEdge() {
        assertCoverage(0.25f, personal = 1f, work = 0.5f)
        assertCoverage(0.75f, personal = 0.5f, work = 1f)
    }

    @Test
    fun overscrollPastEitherEndIsClamped() {
        assertCoverage(-0.2f, personal = 1f, work = 0f)
        assertCoverage(1.2f, personal = 0f, work = 1f)
    }

    private fun coverage(progress: Float, count: Int) =
        (0 until count).map { tileCoverage(highlightSpan(progress, count), it) }

    private fun assertTiles(expected: List<Float>, actual: List<Float>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, 0.0001f) }
    }

    @Test
    fun threeTabsRestOnOneTabAtATime() {
        assertTiles(listOf(1f, 0f, 0f), coverage(0f, 3))
        assertTiles(listOf(0f, 1f, 0f), coverage(1f, 3))
        assertTiles(listOf(0f, 0f, 1f), coverage(2f, 3))
    }

    @Test
    fun betweenTheLastTwoTabsTheHighlightStretchesThenCatchesUp() {
        assertTiles(listOf(0f, 1f, 0.5f), coverage(1.25f, 3))
        assertTiles(listOf(0f, 1f, 1f), coverage(1.5f, 3))
        assertTiles(listOf(0f, 0.5f, 1f), coverage(1.75f, 3))
    }

    @Test
    fun threeTabOverscrollIsClamped() {
        assertTiles(listOf(1f, 0f, 0f), coverage(-0.3f, 3))
        assertTiles(listOf(0f, 0f, 1f), coverage(2.4f, 3))
    }
}
