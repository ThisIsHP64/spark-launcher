package dev.gearturner.sparklauncher.core.design

import android.os.Looper
import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SparkGroupRevealTest {

    @Test
    fun aRowShownByASwitchAppearsAndGoesWithIt() {
        var dots by mutableStateOf(false)
        val drawn = mutableSetOf<String>()
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val owner = ResumedOwner()
        activity.setContentView(
            ComposeView(activity).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setContent {
                    // the switch is read only inside the group's rows, the way a settings page reads its settings
                    SparkGroup {
                        entry(key = "dots") { Shown("dots", drawn) }
                        if (dots) entry(key = "counts") { Shown("counts", drawn) }
                    }
                }
            },
        )
        settle()
        assertEquals(setOf("dots"), drawn)

        drawn.clear()
        dots = true
        settle()
        assertEquals(true, "counts" in drawn)

        drawn.clear()
        dots = false
        settle()
        assertEquals(false, "counts" in drawn)
    }

    @androidx.compose.runtime.Composable
    private fun Shown(name: String, drawn: MutableSet<String>) {
        // records every composition, so a row left out of the group never lands in the set
        SideEffect { drawn += name }
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier)
    }

    // hands the state change to compose and runs the frames it schedules on the main looper
    private fun settle() {
        Snapshot.sendApplyNotifications()
        repeat(FRAMES) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS)) }
    }

    // a plain activity has no lifecycle for compose to follow, so the view is handed one that is resumed
    private class ResumedOwner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry.createUnsafe(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        init {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }
    }

    private companion object {
        const val FRAMES = 5
        const val FRAME_MS = 16L
    }
}
