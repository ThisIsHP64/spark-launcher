package dev.gearturner.sparklauncher.feature.onboarding

import dev.gearturner.sparklauncher.core.model.Gesture
import dev.gearturner.sparklauncher.core.model.GestureAction
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.effectiveAction

/** something to practice on the small phone; the drawer and search versions of a swipe up look different */
internal enum class Lesson { OPEN_DRAWER, OPEN_SEARCH, NOTIFICATIONS, APP_MENU, FOLDER, HOME_MENU }

/** the pages of the introduction, in the order they are shown */
internal enum class OnboardingStep { WELCOME, LAYOUT, SWIPE_UP, SWIPE_DOWN, HOLD_APP, DRAG_APP, HOLD_EMPTY, DOTS, CONTACTS, SERVICE, DONE }

/** the access this page offers, or null when it offers none */
internal val OnboardingStep.access: Access?
    get() = when (this) {
        OnboardingStep.DOTS -> Access.NOTIFICATIONS
        OnboardingStep.CONTACTS -> Access.CONTACTS
        OnboardingStep.SERVICE -> Access.ACCESSIBILITY
        else -> null
    }

/** what this page teaches under [settings], or null when it teaches nothing or the user rebound its swipe */
internal fun OnboardingStep.lesson(settings: LauncherSettings): Lesson? = when (this) {
    OnboardingStep.SWIPE_UP -> when (settings.actionOf(Gesture.SWIPE_UP)) {
        GestureAction.OPEN_DRAWER -> Lesson.OPEN_DRAWER
        GestureAction.OPEN_SEARCH -> Lesson.OPEN_SEARCH
        else -> null
    }
    OnboardingStep.SWIPE_DOWN -> Lesson.NOTIFICATIONS.takeIf { settings.actionOf(Gesture.SWIPE_DOWN) == GestureAction.NOTIFICATIONS }
    OnboardingStep.HOLD_APP -> Lesson.APP_MENU
    OnboardingStep.DRAG_APP -> Lesson.FOLDER
    OnboardingStep.HOLD_EMPTY -> Lesson.HOME_MENU
    else -> null
}

private fun LauncherSettings.actionOf(gesture: Gesture): GestureAction = gestures.bindingFor(gesture).effectiveAction(homeMode)

/** the pages worth showing under [settings]; a swipe the user gave another job is not taught as if it had the usual one */
internal fun stepsFor(settings: LauncherSettings): List<OnboardingStep> = OnboardingStep.entries.filter { step ->
    when (step) {
        OnboardingStep.SWIPE_UP, OnboardingStep.SWIPE_DOWN -> step.lesson(settings) != null
        else -> true
    }
}

/** the page after [step], or null on the last; [step] itself may have just left the list */
internal fun List<OnboardingStep>.after(step: OnboardingStep): OnboardingStep? = firstOrNull { it > step }

/** the page before [step], or null on the first */
internal fun List<OnboardingStep>.before(step: OnboardingStep): OnboardingStep? = lastOrNull { it < step }

/** how many pages come before [step] */
internal fun List<OnboardingStep>.position(step: OnboardingStep): Int = count { it < step }
