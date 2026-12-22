package dev.gearturner.sparklauncher.feature.onboarding

import dev.gearturner.sparklauncher.core.model.Gesture
import dev.gearturner.sparklauncher.core.model.GestureAction
import dev.gearturner.sparklauncher.core.model.GestureBinding
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingStepsTest {

    private val all = stepsFor(LauncherSettings())

    private fun rebound(gesture: Gesture) =
        LauncherSettings().let { it.copy(gestures = it.gestures.with(gesture, GestureBinding(GestureAction.SPARK_SETTINGS))) }

    @Test
    fun aNewInstallSeesEveryPage() {
        assertEquals(OnboardingStep.entries, all)
    }

    @Test
    fun walkingForwardVisitsEveryPageOnceAndStopsAtTheLast() {
        assertEquals(all, generateSequence(OnboardingStep.WELCOME) { all.after(it) }.toList())
        assertNull(all.after(OnboardingStep.DONE))
    }

    @Test
    fun backRetracesForwardAndStopsAtTheFirst() {
        assertEquals(all.reversed(), generateSequence(OnboardingStep.DONE) { all.before(it) }.toList())
        assertNull(all.before(OnboardingStep.WELCOME))
    }

    @Test
    fun swipingUpIsTaughtAsWhatItDoesInEachLayout() {
        assertEquals(Lesson.OPEN_DRAWER, OnboardingStep.SWIPE_UP.lesson(LauncherSettings()))
        assertEquals(Lesson.OPEN_SEARCH, OnboardingStep.SWIPE_UP.lesson(LauncherSettings(homeMode = HomeMode.HOME_ONLY)))
    }

    @Test
    fun aReboundSwipeIsSkippedBothWays() {
        assertEquals(all - OnboardingStep.SWIPE_UP, stepsFor(rebound(Gesture.SWIPE_UP)))
        val steps = stepsFor(rebound(Gesture.SWIPE_DOWN))
        assertEquals(all - OnboardingStep.SWIPE_DOWN, steps)
        assertEquals(OnboardingStep.HOLD_APP, steps.after(OnboardingStep.SWIPE_UP))
        assertEquals(OnboardingStep.SWIPE_UP, steps.before(OnboardingStep.HOLD_APP))
    }

    @Test
    fun positionCountsOnlyThePagesShown() {
        assertEquals(0, all.position(OnboardingStep.WELCOME))
        assertEquals(all.lastIndex, all.position(OnboardingStep.DONE))
        assertEquals(all.lastIndex - 1, stepsFor(rebound(Gesture.SWIPE_UP)).position(OnboardingStep.DONE))
    }
}
