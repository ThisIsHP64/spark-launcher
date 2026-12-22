package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeRulesTest {

    private val size = Size(400f, 727f)
    private val map = PracticeMap(size)

    @Test
    fun aLongEnoughSwipeTheRightWayPasses() {
        assertTrue(swipePassed(Offset(0f, -300f), size.height, up = true))
        assertTrue(swipePassed(Offset(40f, 300f), size.height, up = false))
    }

    @Test
    fun shortBackwardAndSidewaysSwipesDoNot() {
        assertFalse(swipePassed(Offset(0f, -40f), size.height, up = true))
        assertFalse(swipePassed(Offset(0f, 300f), size.height, up = true))
        assertFalse(swipePassed(Offset(0f, -300f), size.height, up = false))
        assertFalse(swipePassed(Offset(320f, -300f), size.height, up = true))
    }

    @Test
    fun theSheetFollowsTheFingerAndStopsAtItsEnds() {
        assertEquals(0f, sheetFollow(Offset(0f, 100f), size.height, up = true), 0f)
        assertEquals(1f, sheetFollow(Offset(0f, -size.height), size.height, up = true), 0f)
        assertEquals(0.5f, sheetFollow(Offset(0f, -size.height * 0.3f), size.height, up = true), 0.001f)
    }

    @Test
    fun theAppItsMateAndTheEmptySpotNeverOverlap() {
        assertTrue(map.onApp(map.app))
        assertTrue(map.onFolderMate(map.folderMate))
        assertTrue(map.onEmptySpot(map.emptySpot))
        assertFalse(map.onFolderMate(map.app))
        assertFalse(map.onEmptySpot(map.app))
        assertFalse(map.onEmptySpot(map.folderMate))
        assertFalse(map.onApp(map.emptySpot))
    }

    @Test
    fun everyDemoStartsAndEndsWithNothingShowingAndFinishesItsGesture() {
        Lesson.entries.forEach { lesson ->
            listOf(0f, 1f).forEach { t ->
                val frame = demoFrame(lesson, t)
                assertEquals("$lesson finger at $t", 0f, frame.finger, 0f)
                assertEquals("$lesson effect at $t", 0f, frame.effect * (1f - frame.reset), 0f)
            }
            assertEquals("$lesson opens", 1f, demoFrame(lesson, 0.84f).effect, 0.001f)
        }
    }

    @Test
    fun theStillPictureShowsTheFingerAtWork() {
        Lesson.entries.forEach { lesson ->
            val frame = demoFrame(lesson, stillFrame(lesson))
            assertEquals(1f, frame.finger, 0f)
            assertTrue("$lesson", frame.effect > 0f || frame.move > 0f)
        }
    }
}
