package dev.gearturner.sparklauncher.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** a 100 pixel icon with a 20 by 10 badge pill and a 2 pixel gap */
class KnockoutHoleTest {

    private fun hole(progress: Float) = knockoutHole(iconWidth = 100f, badgeWidth = 20f, badgeHeight = 10f, gap = 2f, progress = progress)

    @Test
    fun `no badge cuts nothing`() {
        assertNull(hole(0f))
    }

    @Test
    fun `a zero sized icon cuts nothing`() {
        assertNull(knockoutHole(iconWidth = 0f, badgeWidth = 20f, badgeHeight = 10f, gap = 2f, progress = 1f))
    }

    @Test
    fun `a full cut wraps the badge in the top right corner with the gap around it`() {
        val cut = hole(1f)!!
        assertEquals(0.78f, cut.left, DELTA)
        assertEquals(-0.02f, cut.top, DELTA)
        assertEquals(1.02f, cut.right, DELTA)
        assertEquals(0.12f, cut.bottom, DELTA)
        assertEquals(0.07f, cut.cornerRadius, DELTA)
    }

    @Test
    fun `a growing cut stays centered on the badge`() {
        val cut = hole(0.5f)!!
        assertEquals(0.90f, (cut.left + cut.right) / 2, DELTA)
        assertEquals(0.05f, (cut.top + cut.bottom) / 2, DELTA)
        assertEquals(0.12f, cut.right - cut.left, DELTA)
        assertEquals(0.035f, cut.cornerRadius, DELTA)
    }

    @Test
    fun `fractions scale to any drawn size`() {
        val small = hole(1f)!!
        val large = knockoutHole(iconWidth = 300f, badgeWidth = 60f, badgeHeight = 30f, gap = 6f, progress = 1f)!!
        // float math differs in the last bits between sizes, so each edge is compared with a margin
        assertEquals(small.left, large.left, DELTA)
        assertEquals(small.top, large.top, DELTA)
        assertEquals(small.right, large.right, DELTA)
        assertEquals(small.bottom, large.bottom, DELTA)
        assertEquals(small.cornerRadius, large.cornerRadius, DELTA)
    }

    private companion object {
        const val DELTA = 1e-5f
    }
}
