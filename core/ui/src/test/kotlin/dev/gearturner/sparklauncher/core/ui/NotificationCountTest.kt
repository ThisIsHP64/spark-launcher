package dev.gearturner.sparklauncher.core.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NotificationCountTest {

    @Test
    fun countsStopAtNinetyNinePlus() {
        assertEquals("1", notificationCountText(1, Locale.US))
        assertEquals("99", notificationCountText(99, Locale.US))
        assertEquals("99+", notificationCountText(100, Locale.US))
        assertEquals("99+", notificationCountText(4_000, Locale.US))
    }

    @Test
    fun countsUseTheLocalesDigits() {
        assertEquals("٣", notificationCountText(3, Locale.forLanguageTag("ar-EG")))
    }

    @Test
    fun theNumberIsBlackOnLightColorsAndWhiteOnDarkOnes() {
        assertEquals(Color.Black, countTextColor(Color(0xFFFFEB3B)))
        assertEquals(Color.White, countTextColor(Color(0xFF1A237E)))
    }
}
