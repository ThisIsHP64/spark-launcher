package dev.gearturner.sparklauncher.core.ui

import androidx.compose.material3.MotionScheme
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * shared open progress of the app drawer, from 0 closed to 1 open.
 * home and drawer both drive it, so a swipe can start on one surface and settle on the other.
 * drags write the value synchronously so fast flicks never race a queued animation.
 */
@Stable
class DrawerController internal constructor(private val scope: CoroutineScope) {

    private var progress by mutableFloatStateOf(0f)
    private var settleJob: Job? = null

    /**
     * how a released drawer settles, set from the theme. the standard scheme's spring barely
     * overshoots, which matters here because the progress is clamped and an overshoot would read
     * as the sheet stopping dead before it settles.
     */
    internal var settleSpec: AnimationSpec<Float> = spring(dampingRatio = Spring.DampingRatioNoBouncy)

    // where the current drag began, so a release is judged by how far the finger moved, not where it ended
    private var dragging = false
    private var dragStart = 0f

    /** the screen height in pixels; finger travel is divided by it to get progress */
    var travelPx: Float = 1f
        set(value) {
            field = value.coerceAtLeast(1f)
        }

    /** pixels per dp, so the commit distance and fling speed feel the same on every screen */
    var density: Float = 1f
        set(value) {
            field = value.coerceAtLeast(0.1f)
        }

    /** set when the drawer is opened to search, so the field takes focus and raises the keyboard */
    var searchRequested: Boolean by mutableStateOf(false)
        private set

    val value: Float get() = progress
    val isOpen: Boolean get() = progress > 0.5f
    val isVisible: Boolean get() = progress > 0f

    /** positive delta means the finger moved up, which opens the drawer */
    fun dragBy(deltaPx: Float) {
        settleJob?.cancel()
        if (!dragging) {
            dragging = true
            dragStart = progress
        }
        progress = (progress + deltaPx / travelPx).coerceIn(0f, 1f)
    }

    /** velocity is in pixels per second, positive when flinging upward */
    fun settle(velocityPx: Float) {
        val start = if (dragging) dragStart else progress
        val target = settleTarget(
            start = start,
            progress = progress,
            velocityPx = velocityPx,
            travelPx = travelPx,
            flingPx = FLING_THRESHOLD_DP * density,
            commitPx = COMMIT_DISTANCE_DP * density,
        )
        animateTo(target, velocityPx / travelPx)
    }

    fun open() = animateTo(1f, 0f)

    fun openSearch() {
        searchRequested = true
        open()
    }

    fun consumeSearchRequest() {
        searchRequested = false
    }

    fun close() = animateTo(0f, 0f)

    /** jumps shut with no animation, for when the launcher is hidden and nobody would see it move */
    fun snapClosed() {
        dragging = false
        settleJob?.cancel()
        progress = 0f
    }

    private fun animateTo(target: Float, initialVelocity: Float) {
        dragging = false
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = progress,
                targetValue = target,
                initialVelocity = initialVelocity,
                animationSpec = settleSpec,
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }

    private companion object {
        // a quick flick commits at this speed in dp per second, whatever the screen's density
        const val FLING_THRESHOLD_DP = 300f

        // a slow drag commits after this far, so a tall tablet needs no longer a swipe than a phone
        const val COMMIT_DISTANCE_DP = 120f
    }
}

/**
 * where the drawer settles when a drag from [start] is let go at [progress]. a flick past [flingPx]
 * per second goes its way; otherwise moving [commitPx], or half of [travelPx] on a screen too short
 * for that, commits to the other state, and anything less springs back to where the drag began.
 */
internal fun settleTarget(start: Float, progress: Float, velocityPx: Float, travelPx: Float, flingPx: Float, commitPx: Float): Float {
    if (velocityPx > flingPx) return 1f
    if (velocityPx < -flingPx) return 0f
    val moved = (progress - start) * travelPx
    val commit = minOf(commitPx, travelPx / 2f)
    return when {
        moved >= commit -> 1f
        moved <= -commit -> 0f
        else -> if (start > 0.5f) 1f else 0f
    }
}

/** lets menus inside the drawer close it, for example before opening the widget picker */
val LocalDrawer = staticCompositionLocalOf<DrawerController?> { null }

@Composable
fun rememberDrawerController(): DrawerController {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val settle = MotionScheme.standard().defaultSpatialSpec<Float>()
    return remember(scope) { DrawerController(scope) }.also {
        it.density = density
        it.settleSpec = settle
    }
}
