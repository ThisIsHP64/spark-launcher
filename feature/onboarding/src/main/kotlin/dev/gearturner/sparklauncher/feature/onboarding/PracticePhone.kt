package dev.gearturner.sparklauncher.feature.onboarding

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class Attempt { None, Missed, Passed }

/** what the practice phone is doing: following a finger, playing out a result, or idle with the ghost finger showing how */
@Stable
internal class PracticeState(private val scope: CoroutineScope, private val spring: AnimationSpec<Float>) {
    var attempt by mutableStateOf(Attempt.None)
        private set

    /** false while the page is only showing how, until the user asks for a turn */
    var trying by mutableStateOf(false)
        private set

    /** the phone answers to touch only between asking for a turn and getting the gesture right */
    val live: Boolean get() = trying && attempt != Attempt.Passed

    var touching by mutableStateOf(false)
        private set

    /** a finger is down on something it can hold, which grows a little like a real icon */
    var pressing by mutableStateOf(false)

    // while a finger is down the scene follows it directly; the animation takes over from there on release
    private var followed by mutableFloatStateOf(0f)
    private val played = Animatable(0f)
    val effect: Float get() = if (touching) followed else played.value

    /** how far the held app has been carried; it glides home when dropped in the wrong place */
    private var carried by mutableStateOf(Offset.Zero)
    private val lift = Animatable(0f)
    val carry: Offset get() = carried * lift.value
    val lifted: Float get() = lift.value

    val burst = Animatable(0f)
    private val demo = Animatable(0f)
    private val demoStrength = Animatable(1f)

    fun demoFrame(lesson: Lesson): DemoFrame = demoFrame(lesson, demo.value) * demoStrength.value

    fun startTrying() {
        trying = true
    }

    fun begin() {
        touching = true
        followed = 0f
        carried = Offset.Zero
    }

    fun follow(amount: Float) {
        followed = amount
    }

    fun pickUp() {
        scope.launch { lift.animateTo(1f, spring) }
    }

    fun carryTo(offset: Offset) {
        carried = offset
    }

    fun miss() {
        if (attempt != Attempt.Passed) attempt = Attempt.Missed
        release(0f)
        scope.launch { lift.animateTo(0f, spring) }
    }

    fun pass() {
        attempt = Attempt.Passed
        release(1f)
        scope.launch {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(BURST_MS, easing = LinearOutSlowInEasing))
        }
    }

    private fun release(target: Float) {
        pressing = false
        scope.launch {
            played.snapTo(effect)
            touching = false
            played.animateTo(target, spring)
        }
    }

    /** repeats the gesture until cancelled, after a pause so it does not talk over the user's own try */
    suspend fun demonstrate(lesson: Lesson) {
        // asking for a turn mid demo settles home back first; a finger already down cannot wait for that
        if (!touching && demo.value > 0f) demoStrength.animateTo(0f, tween(DEMO_FADE_MS))
        demo.snapTo(0f)
        demoStrength.snapTo(1f)
        // during a turn the ghost stays away unless the user missed and could use a reminder
        if (touching || attempt == Attempt.Passed || (trying && attempt == Attempt.None)) return
        // a loop with no duration would spin, so with animations off one clear moment is shown instead
        if (!ValueAnimator.areAnimatorsEnabled()) {
            demo.snapTo(stillFrame(lesson))
            return
        }
        delay(if (attempt == Attempt.None) DEMO_FIRST_DELAY_MS else DEMO_AGAIN_DELAY_MS)
        while (true) {
            demo.snapTo(0f)
            demo.animateTo(1f, tween(DEMO_MS, easing = LinearEasing))
        }
    }
}

@Composable
internal fun rememberPracticeState(lesson: Lesson): PracticeState {
    val scope = rememberCoroutineScope()
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    return remember(lesson, scope) { PracticeState(scope, spring) }
}

/** a small home screen that answers to the one gesture [lesson] teaches */
@Composable
internal fun PracticePhone(lesson: Lesson, state: PracticeState, height: Dp) {
    val haptics = LocalHapticFeedback.current
    val pass by rememberUpdatedState {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        state.pass()
    }
    val description = stringResource(R.string.onboarding_phone_description)
    val action = stringResource(R.string.onboarding_phone_action)
    val colors = sketchColors()
    val ghost = MaterialTheme.colorScheme.onSurface
    LaunchedEffect(state, lesson, state.touching, state.attempt, state.trying) { state.demonstrate(lesson) }
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .phoneFrame(height, colors)
                .semantics {
                    contentDescription = description
                    if (state.live) {
                        role = Role.Button
                        // a screen reader keeps swipes and holds for itself, so activating the phone does the gesture
                        onClick(action) {
                            pass()
                            true
                        }
                    }
                }
                .pointerInput(lesson, state) {
                    val map = PracticeMap(size.toSize())
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // left unconsumed, so a short screen can still scroll from here
                        if (!state.live) return@awaitEachGesture
                        down.consume()
                        state.begin()
                        val passed = when (lesson) {
                            Lesson.OPEN_DRAWER, Lesson.OPEN_SEARCH -> trackSwipe(down.id, down.position, up = true, state)
                            Lesson.NOTIFICATIONS -> trackSwipe(down.id, down.position, up = false, state)
                            Lesson.APP_MENU -> trackHold(down.id, down.position, map.onApp(down.position), state)
                            Lesson.HOME_MENU -> trackHold(down.id, down.position, map.onEmptySpot(down.position), state)
                            Lesson.FOLDER -> {
                                val held = trackHold(down.id, down.position, map.onApp(down.position), state)
                                if (held) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                held && trackCarry(down.id, down.position, map, state)
                            }
                        }
                        if (passed) pass() else state.miss()
                        // a menu opens while the finger is still down, so the rest of this touch means nothing
                        awaitLift(down.id)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val demo = state.demoFrame(lesson)
                val map = PracticeMap(size)
                drawPractice(
                    lesson = lesson,
                    colors = colors,
                    map = map,
                    effect = maxOf(state.effect, demo.effect).coerceAtLeast(0f),
                    held = if (state.pressing) 1f else maxOf(state.lifted, demo.hold * demo.finger),
                    carry = if (state.lifted > 0f) state.carry else (map.folderMate - map.app) * demo.move,
                    reset = demo.reset,
                )
                if (demo.finger > 0f) drawGhost(fingerAt(lesson, map, size, demo.move), demo, ghost)
            }
        }
        SparkBurst({ state.burst.value }, Modifier.requiredSize(height * BURST_SIZE))
    }
}

/** where the ghost finger is, [move] of the way along its path */
private fun fingerAt(lesson: Lesson, map: PracticeMap, size: Size, move: Float): Offset {
    val low = Offset(size.width / 2f, size.height * 0.78f)
    val high = Offset(size.width / 2f, size.height * 0.22f)
    return when (lesson) {
        Lesson.OPEN_DRAWER, Lesson.OPEN_SEARCH -> lerp(low, high, move)
        Lesson.NOTIFICATIONS -> lerp(high, low, move)
        Lesson.APP_MENU -> map.app
        Lesson.FOLDER -> lerp(map.app, map.folderMate, move)
        Lesson.HOME_MENU -> map.emptySpot
    }
}

/** moves the sheet with the finger; true when it was let go far enough along */
private suspend fun AwaitPointerEventScope.trackSwipe(id: PointerId, start: Offset, up: Boolean, state: PracticeState): Boolean {
    var travel = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return false
        travel = change.position - start
        // consuming keeps a page that scrolls on a short screen from taking the swipe
        change.consume()
        if (!change.pressed) return swipePassed(travel, size.height.toFloat(), up)
        state.follow(sheetFollow(travel, size.height.toFloat(), up))
    }
}

/** true once a finger that landed on the right thing has stayed put for as long as a real long press */
private suspend fun AwaitPointerEventScope.trackHold(id: PointerId, start: Offset, onTarget: Boolean, state: PracticeState): Boolean {
    state.pressing = onTarget
    val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
            change.consume()
            if (!change.pressed || (change.position - start).getDistance() > viewConfiguration.touchSlop) break
        }
    }
    return onTarget && ended == null
}

/** carries the held app with the finger; true when it was dropped on the other one */
private suspend fun AwaitPointerEventScope.trackCarry(id: PointerId, start: Offset, map: PracticeMap, state: PracticeState): Boolean {
    state.pickUp()
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return false
        change.consume()
        if (!change.pressed) return map.onFolderMate(map.app + change.position - start)
        state.carryTo(change.position - start)
    }
}

private suspend fun AwaitPointerEventScope.awaitLift(id: PointerId) {
    while (currentEvent.changes.any { it.id == id && it.pressed }) awaitPointerEvent().changes.forEach { it.consume() }
}

private const val DEMO_MS = 2_800
private const val DEMO_FIRST_DELAY_MS = 500L
private const val DEMO_AGAIN_DELAY_MS = 1_400L
private const val DEMO_FADE_MS = 200
private const val BURST_MS = 800

/** the burst's size beside the phone's height, wider than the phone so its sparks clear the sides */
internal const val BURST_SIZE = 0.8f
