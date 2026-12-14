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
}
