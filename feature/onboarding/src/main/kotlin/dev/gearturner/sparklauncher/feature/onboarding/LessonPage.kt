package dev.gearturner.sparklauncher.feature.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** one gesture to practice: the phone, a line saying how the try went, and what the gesture is for */
@Composable
internal fun LessonPage(lesson: Lesson) {
    val state = rememberPracticeState(lesson)
    BoxWithConstraints {
        // as large as fits beside the words, since a bigger phone is easier to swipe on
        val phone = (maxHeight - WordsHeight).coerceIn(MinPhone, MaxPhone)
        OnboardingPage(stringResource(lesson.title), stringResource(lesson.body)) {
            PracticePhone(lesson, state, phone)
            PracticeStatus(lesson, state)
        }
    }
}

/** the way into a turn, then how it is going; both take the same room, so the phone never shifts */
@Composable
private fun PracticeStatus(lesson: Lesson, state: PracticeState) {
    val status = when {
        !state.trying -> null
        state.attempt == Attempt.None -> R.string.onboarding_your_turn
        state.attempt == Attempt.Missed -> lesson.retry
        else -> R.string.onboarding_try_passed
    }
    Crossfade(status, animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(), label = "status") { shown ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StatusHeight),
        ) {
            if (shown == null) {
                FilledTonalButton(onClick = state::startTrying) { Text(stringResource(R.string.onboarding_try)) }
            } else {
                Text(
                    stringResource(shown),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

private val Lesson.title: Int
    @StringRes get() = when (this) {
        Lesson.OPEN_DRAWER -> R.string.onboarding_lesson_drawer_title
        Lesson.OPEN_SEARCH -> R.string.onboarding_lesson_search_title
        Lesson.NOTIFICATIONS -> R.string.onboarding_lesson_notifications_title
        Lesson.APP_MENU -> R.string.onboarding_lesson_app_menu_title
        Lesson.FOLDER -> R.string.onboarding_lesson_folder_title
        Lesson.HOME_MENU -> R.string.onboarding_lesson_home_menu_title
    }

private val Lesson.body: Int
    @StringRes get() = when (this) {
        Lesson.OPEN_DRAWER -> R.string.onboarding_lesson_drawer_body
        Lesson.OPEN_SEARCH -> R.string.onboarding_lesson_search_body
        Lesson.NOTIFICATIONS -> R.string.onboarding_lesson_notifications_body
        Lesson.APP_MENU -> R.string.onboarding_lesson_app_menu_body
        Lesson.FOLDER -> R.string.onboarding_lesson_folder_body
        Lesson.HOME_MENU -> R.string.onboarding_lesson_home_menu_body
    }

private val Lesson.retry: Int
    @StringRes get() = when (this) {
        Lesson.OPEN_DRAWER, Lesson.OPEN_SEARCH -> R.string.onboarding_retry_swipe_up
        Lesson.NOTIFICATIONS -> R.string.onboarding_retry_swipe_down
        Lesson.APP_MENU -> R.string.onboarding_retry_app_menu
        Lesson.FOLDER -> R.string.onboarding_retry_folder
        Lesson.HOME_MENU -> R.string.onboarding_retry_home_menu
    }

private val StatusHeight = 56.dp

// room for the status, a title, and two lines of text at the default font size
private val WordsHeight = 240.dp
private val MinPhone = 240.dp
private val MaxPhone = 440.dp
