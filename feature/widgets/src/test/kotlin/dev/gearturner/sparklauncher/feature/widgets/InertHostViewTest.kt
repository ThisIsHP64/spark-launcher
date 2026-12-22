package dev.gearturner.sparklauncher.feature.widgets

import android.view.Gravity
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InertHostViewTest {

    private val context get() = RuntimeEnvironment.getApplication()

    /** lays out a preview whose root has the given size params in a 197 by 281 frame, a 2 by 2 widget */
    private fun layOutContent(width: Int, height: Int): View {
        val host = InertHostView(context)
        val content = View(context)
        host.addView(content, FrameLayout.LayoutParams(width, height, Gravity.CENTER))
        host.measure(
            MeasureSpec.makeMeasureSpec(FRAME_WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(FRAME_HEIGHT, MeasureSpec.EXACTLY),
        )
        host.layout(0, 0, FRAME_WIDTH, FRAME_HEIGHT)
        return content
    }

    @Test
    fun oversizedContentShrinksToFitTheFrameAndStaysCentered() {
        val content = layOutContent(380, 380)

        assertEquals(380, content.width)
        assertEquals(FRAME_WIDTH / 380f, content.scaleX, TOLERANCE)
        assertEquals(content.scaleX, content.scaleY, 0f)
        assertEquals(FRAME_WIDTH / 2f, (content.left + content.right) / 2f, 1f)
        assertEquals(FRAME_HEIGHT / 2f, (content.top + content.bottom) / 2f, 1f)
    }

    @Test
    fun contentThatFillsTheFrameKeepsItsScale() {
        val content = layOutContent(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)

        assertEquals(FRAME_WIDTH, content.width)
        assertEquals(1f, content.scaleX, 0f)
    }

    @Test
    fun smallerContentIsNeverEnlarged() {
        assertEquals(1f, layOutContent(100, 100).scaleX, 0f)
    }

    @Test
    fun theTighterSideDecidesTheScale() {
        assertEquals(0.5f, previewFitScale(100, 400, 200, 200), TOLERANCE)
        assertEquals(0.25f, previewFitScale(800, 100, 200, 200), TOLERANCE)
    }

    @Test
    fun emptySizesLeaveTheScaleAlone() {
        assertEquals(1f, previewFitScale(0, 380, 197, 281), 0f)
        assertEquals(1f, previewFitScale(380, 380, 0, 281), 0f)
    }

    private companion object {
        const val FRAME_WIDTH = 197
        const val FRAME_HEIGHT = 281
        const val TOLERANCE = 0.001f
    }
}
