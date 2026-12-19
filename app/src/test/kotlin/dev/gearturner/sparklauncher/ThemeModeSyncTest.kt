package dev.gearturner.sparklauncher

import android.app.UiModeManager
import dev.gearturner.sparklauncher.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeSyncTest {

    @Test
    fun eachChoiceMapsToTheMatchingNightMode() {
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, ThemeMode.SYSTEM.toNightMode())
        assertEquals(UiModeManager.MODE_NIGHT_NO, ThemeMode.LIGHT.toNightMode())
        assertEquals(UiModeManager.MODE_NIGHT_YES, ThemeMode.DARK.toNightMode())
    }
}
