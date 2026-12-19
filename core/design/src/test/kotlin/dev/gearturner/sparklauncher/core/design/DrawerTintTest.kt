package dev.gearturner.sparklauncher.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// color keeps alpha in 8 bits, so a tint's alpha can be off by one step
private const val ALPHA_STEP = 1f / 255f

class DrawerTintTest {

    // the dark scheme's surface container highest a pixel 10 drew from a purple wallpaper
    private val neutral = Color(0xFF28242D)

    @Test
    fun darkTintIsNearBlackAtItsTunedOpacity() {
        val tint = LauncherTokens.drawerTint(neutral, dark = true)
        assertEquals(LauncherTokens.DrawerTintAlphaDark, tint.alpha, ALPHA_STEP)
        assertTrue("luminance was ${tint.luminance()}", tint.copy(alpha = 1f).luminance() < 0.01f)
    }

    @Test
    fun lightTintIsNearWhiteAtItsTunedOpacity() {
        val tint = LauncherTokens.drawerTint(neutral, dark = false)
        assertEquals(LauncherTokens.DrawerTintAlphaLight, tint.alpha, ALPHA_STEP)
        assertTrue("luminance was ${tint.luminance()}", tint.copy(alpha = 1f).luminance() > 0.9f)
    }

    @Test
    fun darkTintStaysNearNeutralSoTheWallpaperCarriesTheColor() {
        val tint = LauncherTokens.drawerTint(neutral, dark = true)
        val spread = maxOf(tint.red, tint.green, tint.blue) - minOf(tint.red, tint.green, tint.blue)
        assertTrue("tint spread was $spread", spread <= 12f / 255f)
    }
}
