package dev.gearturner.sparklauncher.core.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.gearturner.sparklauncher.core.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DragSettleTest {

    private fun session() = DragSession(
        payload = DragPayload.NewApp(AppKey("com.example", "Main", 0), canUninstall = false),
        origin = DragOrigin.Home,
        icon = null,
        sizePx = Size(100f, 100f),
        grabOffset = Offset(50f, 50f),
        fingerInRoot = Offset(200f, 200f),
    )

    /** a controller whose drops wait until the test settles them, like a database write */
    private class Deferred {
        val controller = DragController()
        var pending: (() -> Unit)? = null

        init {
            controller.dropHandler = DropHandler { _, onSettled -> pending = onSettled }
        }
    }

    @Test
    fun aReleasedDragStaysSettlingUntilItsDropIsWritten() {
        val d = Deferred()
        val dragged = session()
        d.controller.start(dragged)
        var settled = 0
        d.controller.drop { settled++ }
        assertNull(d.controller.session)
        assertSame(dragged, d.controller.settling)
        assertEquals(0, settled)
        d.pending!!.invoke()
        assertNull(d.controller.settling)
        assertEquals(1, settled)
    }

    @Test
    fun theShrinkHoldsUntilSettledSoARemovedItemDoesNotGrowBack() {
        val d = Deferred()
        d.controller.start(session())
        d.controller.overDropTarget = true
        d.controller.drop {}
        assertTrue(d.controller.overDropTarget)
        d.pending!!.invoke()
        assertFalse(d.controller.overDropTarget)
    }

    @Test
    fun aLateSettleNeverClearsANewerDrag() {
        val d = Deferred()
        val first = session()
        d.controller.start(first)
        d.controller.drop {}
        val firstSettle = d.pending!!
        // the hold timed out and the user picked something else up before the first write finished
        d.controller.finishSettling(first)
        val second = session().copy(fingerInRoot = Offset(10f, 10f))
        d.controller.start(second)
        d.controller.drop {}
        firstSettle()
        assertSame(second, d.controller.settling)
    }

    @Test
    fun cancellingClearsEverything() {
        val d = Deferred()
        d.controller.start(session())
        d.controller.overDropTarget = true
        d.controller.cancel()
        assertNull(d.controller.session)
        assertNull(d.controller.settling)
        assertFalse(d.controller.overDropTarget)
    }
}
