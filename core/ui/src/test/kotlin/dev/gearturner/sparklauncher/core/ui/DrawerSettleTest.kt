package dev.gearturner.sparklauncher.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** a 2000 pixel tall screen, a 600 pixel per second flick, and a 300 pixel commit distance */
class DrawerSettleTest {

    private fun settle(start: Float, progress: Float, velocity: Float = 0f, travel: Float = 2000f) =
        settleTarget(start, progress, velocity, travel, flingPx = 600f, commitPx = 300f)

    @Test
    fun aSlowDragOpensOnceItPassesTheCommitDistance() {
        // 300 pixels is far short of the halfway mark at 1000
        assertEquals(1f, settle(start = 0f, progress = 0.16f))
        assertEquals(0f, settle(start = 0f, progress = 0.14f))
    }

    @Test
    fun aSlowDragDownFromOpenClosesOnceItPassesTheCommitDistance() {
        assertEquals(0f, settle(start = 1f, progress = 0.84f))
        assertEquals(1f, settle(start = 1f, progress = 0.9f))
    }

    @Test
    fun aFlickGoesItsOwnWayEvenAfterAShortDrag() {
        assertEquals(1f, settle(start = 0f, progress = 0.02f, velocity = 700f))
        assertEquals(0f, settle(start = 0f, progress = 0.4f, velocity = -700f))
    }

    @Test
    fun aShortScreenCommitsAtHalfwayWhenThatIsCloser() {
        assertEquals(1f, settle(start = 0f, progress = 0.5f, travel = 400f))
        assertEquals(0f, settle(start = 0f, progress = 0.45f, travel = 400f))
    }
}
