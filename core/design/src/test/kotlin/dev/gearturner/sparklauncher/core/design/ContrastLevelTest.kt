package dev.gearturner.sparklauncher.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastLevelTest {

    @Test
    fun beforeAndroid14EverySchemeIsStandardContrast() {
        assertEquals(0.0, contrastLevel(33) { 1f }, 0.0)
    }

    @Test
    fun fromAndroid14TheSystemSettingIsUsed() {
        assertEquals(0.5, contrastLevel(34) { 0.5f }, 1e-6)
        assertEquals(-1.0, contrastLevel(36) { -1f }, 1e-6)
    }

    @Test
    fun aReadingOutsideTheRangeIsClamped() {
        assertEquals(1.0, contrastLevel(34) { 3f }, 0.0)
        assertEquals(-1.0, contrastLevel(34) { -2f }, 0.0)
    }
}
