package dev.gearturner.sparklauncher.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun settingsWrittenBeforeThePageIndicatorSwitchStillShowIt() {
        val decoded = json.decodeFromString(LauncherSettings.serializer(), """{"showHomeLabels":false}""")
        assertTrue(decoded.showPageIndicator)
    }

    @Test
    fun aHiddenPageIndicatorSurvivesARoundTrip() {
        val settings = LauncherSettings(showPageIndicator = false)
        val back = json.decodeFromString(LauncherSettings.serializer(), json.encodeToString(LauncherSettings.serializer(), settings))
        assertEquals(settings, back)
    }

    @Test
    fun theIntroductionIsDueOnNewInstallsAndUpdatesUntilItIsDone() {
        assertEquals(false, LauncherSettings().onboardingDone)
        val updated = json.decodeFromString(LauncherSettings.serializer(), """{"defaultLayoutApplied":true}""")
        assertEquals(false, updated.onboardingDone)
        val saved = json.encodeToString(LauncherSettings.serializer(), updated.copy(onboardingDone = true))
        assertTrue(json.decodeFromString(LauncherSettings.serializer(), saved).onboardingDone)
    }

    @Test
    fun homeIsOnlyFilledWithAppsAfterTheStarterLayout() {
        assertEquals(false, LauncherSettings(homeMode = HomeMode.HOME_ONLY).fillsHomeWithApps)
        assertTrue(LauncherSettings(homeMode = HomeMode.HOME_ONLY, defaultLayoutApplied = true).fillsHomeWithApps)
        assertEquals(false, LauncherSettings(defaultLayoutApplied = true).fillsHomeWithApps)
    }
}
