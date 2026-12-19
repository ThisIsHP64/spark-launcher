package dev.gearturner.sparklauncher.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenClassTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun theSplitFallsAtTheTabletCutoff() {
        assertEquals(ScreenClass.COMPACT, ScreenClass.of(0))
        assertEquals(ScreenClass.COMPACT, ScreenClass.of(599))
        assertEquals(ScreenClass.LARGE, ScreenClass.of(600))
        assertEquals(ScreenClass.LARGE, ScreenClass.of(900))
    }

    @Test
    fun olderSettingsGetTheLockScrollerAndWebSearchDefaults() {
        val decoded = json.decodeFromString(LauncherSettings.serializer(), """{"homeColumns":5}""")
        assertEquals(false, decoded.homeLocked)
        assertEquals(true, decoded.drawerFastScroller)
        assertEquals(true, decoded.searchWeb)
    }

    @Test
    fun olderSettingsKeepPlainDotsWithoutCounts() {
        val decoded = json.decodeFromString(LauncherSettings.serializer(), """{"notificationDots":true}""")
        assertEquals(false, decoded.notificationCounts)
    }

    @Test
    fun settingsWrittenBeforeScreenClassesKeepTheirGridAsTheCompactOne() {
        val old = """{"homeColumns":5,"homeRows":6,"dockSlots":3,"drawerColumns":5}"""
        val decoded = json.decodeFromString(LauncherSettings.serializer(), old)
        assertEquals(GridProfile(5, 6, 3, 5), decoded.grid(ScreenClass.COMPACT))
        assertEquals(GridProfile.LARGE_DEFAULT, decoded.grid(ScreenClass.LARGE))
        assertEquals(emptySet<String>(), decoded.seededLayouts)
    }

    @Test
    fun changingOneClassLeavesTheOtherAsItWas() {
        val start = LauncherSettings()
        val large = start.withGrid(ScreenClass.LARGE, GridProfile(7, 6, 5, 7))
        assertEquals(start.grid(ScreenClass.COMPACT), large.grid(ScreenClass.COMPACT))
        assertEquals(GridProfile(7, 6, 5, 7), large.grid(ScreenClass.LARGE))

        val compact = large.withGrid(ScreenClass.COMPACT, GridProfile(5, 5, 5, 5))
        assertEquals(GridProfile(5, 5, 5, 5), compact.grid(ScreenClass.COMPACT))
        assertEquals(GridProfile(7, 6, 5, 7), compact.grid(ScreenClass.LARGE))
    }

    @Test
    fun theLargeGridIsClampedLikeTheCompactOne() {
        val wild = LauncherSettings(largeGrid = GridProfile(40, 0, -2, 99)).sanitized()
        assertEquals(GridProfile(8, 3, 0, 7), wild.grid(ScreenClass.LARGE))
    }

    @Test
    fun aRoundTripKeepsBothGridsAndSeededLayouts() {
        val settings = LauncherSettings(largeGrid = GridProfile(7, 5, 6, 6), seededLayouts = setOf("drawer", "drawer_large"))
        val back = json.decodeFromString(LauncherSettings.serializer(), json.encodeToString(LauncherSettings.serializer(), settings))
        assertEquals(settings, back)
    }
}
