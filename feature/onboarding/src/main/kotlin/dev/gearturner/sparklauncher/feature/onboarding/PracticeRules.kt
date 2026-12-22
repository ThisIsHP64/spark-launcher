package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs

// what counts as doing a gesture on the practice phone. kept apart from drawing and touch handling,
// and apart from home's own detector, so practicing can be forgiving without changing the real thing

/** where things sit on a phone of [size] pixels */
internal class PracticeMap(private val size: Size) {
    private val cell = size.width / COLUMNS

    /** a finger covers more than a small icon, so touches just beside one still count */
    private val reach = cell * 0.55f

    fun icon(row: Int, column: Int): Offset = Offset(cell * (column + 0.5f), size.height / ROWS * (row + 0.75f))

    val app: Offset = icon(APP_ROW, APP_COLUMN)
    val folderMate: Offset = icon(MATE_ROW, MATE_COLUMN)
    val emptySpot: Offset = Offset(size.width / 2f, size.height * 0.24f)

    fun onApp(point: Offset): Boolean = (point - app).getDistance() <= reach
    fun onFolderMate(point: Offset): Boolean = (point - folderMate).getDistance() <= reach

    /** the rows above the first icons are bare */
    fun onEmptySpot(point: Offset): Boolean = point.y < icon(MATE_ROW, 0).y - reach

    companion object {
        const val APP_ROW = 4
        const val APP_COLUMN = 0
        const val MATE_ROW = 3
        const val MATE_COLUMN = 2
    }
}

/** how far open a sheet is after the finger moved [travel] on a phone [height] tall; [up] is the way that opens it */
internal fun sheetFollow(travel: Offset, height: Float, up: Boolean): Float =
    ((if (up) -travel.y else travel.y) / (height * FULL_TRAVEL)).coerceIn(0f, 1f)

/** true when [travel] was long enough the right way and more vertical than sideways */
internal fun swipePassed(travel: Offset, height: Float, up: Boolean): Boolean =
    abs(travel.y) > abs(travel.x) && sheetFollow(travel, height, up) >= PASS_AT

/** one moment of the ghost finger showing a gesture */
internal class DemoFrame(
    /** how visible the finger is */
    val finger: Float,
    /** how far along its path the finger is */
    val move: Float,
    /** how much of a long press has gone by */
    val hold: Float,
    /** how far the thing the gesture opens has opened */
    val effect: Float,
    /** how far a finished folder has faded back into the two apps it was made from */
    val reset: Float = 0f,
) {
    /** the same moment settled back toward an untouched home, which it reaches at 0 */
    operator fun times(strength: Float) = DemoFrame(finger * strength, move * strength, hold * strength, effect * strength, reset)
}

/** the loop at [t] from 0 to 1. it starts and ends with nothing showing, so it repeats without a jump */
internal fun demoFrame(lesson: Lesson, t: Float): DemoFrame {
    val finger = span(t, 0f, 0.1f) * (1f - span(t, 0.7f, 0.8f))
    val close = 1f - span(t, 0.88f, 1f)
    return when (lesson) {
        // the sheet stays under the finger, as it does for a real one
        Lesson.OPEN_DRAWER, Lesson.OPEN_SEARCH, Lesson.NOTIFICATIONS -> {
            val move = ease(span(t, 0.18f, 0.6f))
            DemoFrame(finger, move, 0f, move * ease(close))
        }
        Lesson.APP_MENU, Lesson.HOME_MENU -> DemoFrame(finger, 0f, span(t, 0.12f, 0.4f), ease(span(t, 0.4f, 0.5f)) * ease(close))
        // the folder fades rather than closing, since undoing the drop would show the gesture backward
        Lesson.FOLDER -> DemoFrame(
            finger = finger,
            move = ease(span(t, 0.35f, 0.62f)),
            hold = span(t, 0.12f, 0.32f),
            effect = ease(span(t, 0.7f, 0.78f)),
            reset = ease(span(t, 0.86f, 1f)),
        )
    }
}

/** the moment of the loop shown as a still picture when system animations are off */
internal fun stillFrame(lesson: Lesson): Float = when (lesson) {
    Lesson.FOLDER -> 0.5f
    else -> 0.6f
}

internal fun span(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

internal fun ease(x: Float): Float = x * x * (3f - 2f * x)

// moving a finger this share of the phone's height opens a sheet all the way
private const val FULL_TRAVEL = 0.6f
private const val PASS_AT = 0.35f
