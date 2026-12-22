package dev.gearturner.sparklauncher.feature.onboarding

import android.app.Activity
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.gearturner.sparklauncher.core.design.SparkTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/**
 * drives the practice phone with real touch events. it is one test because compose's frame clock
 * belongs to the first test of a run, and later tests in the same run would never see a frame.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h800dp-mdpi")
class PracticeTouchTest {

    @Test
    fun eachLessonAcceptsItsGestureAndRefusesOthers() {
        // the ghost finger loops forever, so frames must come from the test clock rather than as fast as they can
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME_MS))

        practice(Lesson.OPEN_DRAWER, started = false) { _ ->
            swipe(Offset(100f, 300f), Offset(100f, 100f))
            assertEquals("the phone waits for try it", Attempt.None, attempt())
            state().startTrying()
            settle(300)
            swipe(Offset(100f, 200f), Offset(100f, 180f))
            assertEquals(Attempt.Missed, attempt())
            swipe(Offset(100f, 300f), Offset(100f, 100f))
            assertEquals(Attempt.Passed, attempt())
            assertEquals(1f, state().effect, 0.02f)
            swipe(Offset(100f, 200f), Offset(100f, 180f))
            assertEquals("a finished phone is locked", Attempt.Passed, attempt())
            assertEquals(1f, state().effect, 0.02f)
        }
        practice(Lesson.NOTIFICATIONS) { _ ->
            swipe(Offset(100f, 300f), Offset(100f, 100f))
            assertEquals(Attempt.Missed, attempt())
            swipe(Offset(100f, 60f), Offset(100f, 280f))
            assertEquals(Attempt.Passed, attempt())
        }
        practice(Lesson.APP_MENU) { map ->
            hold(map.app, SHORT_MS)
            assertEquals(Attempt.Missed, attempt())
            hold(map.emptySpot, LONG_MS)
            assertEquals(Attempt.Missed, attempt())
            hold(map.app, LONG_MS)
            assertEquals(Attempt.Passed, attempt())
        }
        practice(Lesson.HOME_MENU) { map ->
            hold(map.app, LONG_MS)
            assertEquals(Attempt.Missed, attempt())
            hold(map.emptySpot, LONG_MS)
            assertEquals(Attempt.Passed, attempt())
        }
        practice(Lesson.FOLDER) { map ->
            // dragging before the hold has registered carries nothing
            swipe(map.app, map.folderMate)
            assertEquals(Attempt.Missed, attempt())
            swipe(map.app, map.emptySpot, holdMs = LONG_MS)
            assertEquals(Attempt.Missed, attempt())
            assertEquals(0f, state().lifted, 0.02f)
            swipe(map.app, map.folderMate, holdMs = LONG_MS)
            assertEquals(Attempt.Passed, attempt())
        }
    }

    private lateinit var view: ComposeView
    private lateinit var current: PracticeState
    private fun state() = current
    private fun attempt() = current.attempt

    private fun practice(lesson: Lesson, started: Boolean = true, body: (PracticeMap) -> Unit) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val owner = ResumedOwner()
        view = ComposeView(activity).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                SparkTheme {
                    CompositionLocalProvider(LocalViewConfiguration provides QuickPress(LocalViewConfiguration.current)) {
                        Box { rememberPracticeState(lesson).also { current = it }.let { PracticePhone(lesson, it, PHONE_DP.dp) } }
                    }
                }
            }
        }
        activity.setContentView(view)
        settle(100)
        if (started) state().startTrying()
        settle(300)
        body(PracticeMap(Size(PHONE_DP * PHONE_ASPECT - 2 * FRAME, PHONE_DP - 2 * FRAME)))
        view.disposeComposition()
        owner.destroy()
    }

    private fun hold(at: Offset, ms: Long) = swipe(at, at, ms)

    private fun swipe(from: Offset, to: Offset, holdMs: Long = 0) {
        val down = SystemClock.uptimeMillis()
        send(down, MotionEvent.ACTION_DOWN, from)
        // compose times a long press on the wall clock, in two waits that each need the looper to run in between
        repeat((holdMs / FRAME_MS).toInt()) {
            Thread.sleep(FRAME_MS)
            settle(FRAME_MS)
        }
        if (from != to) (1..STEPS).forEach { send(down, MotionEvent.ACTION_MOVE, from + (to - from) * (it / STEPS.toFloat())); settle(FRAME_MS) }
        send(down, MotionEvent.ACTION_UP, to)
        settle(1_000)
    }

    private fun send(down: Long, action: Int, at: Offset) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x + FRAME + PHONE_LEFT, at.y + FRAME, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun settle(ms: Long) = repeat((ms / FRAME_MS).toInt()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS)) }

    /** a shorter long press, so the test does not spend seconds holding still */
    private class QuickPress(real: ViewConfiguration) : ViewConfiguration by real {
        override val longPressTimeoutMillis: Long = PRESS_MS
    }

    private class ResumedOwner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)

        init {
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
        }

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    }

    private companion object {
        const val PHONE_DP = 400f
        const val FRAME = 6f

        // the burst is the widest thing in the box, and the phone is centered in it
        const val PHONE_LEFT = (PHONE_DP * BURST_SIZE - PHONE_DP * PHONE_ASPECT) / 2f
        const val STEPS = 8
        const val FRAME_MS = 16L
        const val PRESS_MS = 100L
        const val SHORT_MS = 0L
        const val LONG_MS = 300L
    }
}
