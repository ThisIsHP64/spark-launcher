package dev.gearturner.sparklauncher.feature.onboarding

import dev.gearturner.sparklauncher.core.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessTest {

    private fun state(
        access: Access,
        settings: LauncherSettings = LauncherSettings(),
        granted: Set<Access> = emptySet(),
        refused: List<Access> = emptyList(),
        noPage: Set<Access> = emptySet(),
    ) = accessState(access, settings, granted, refused, noPage)

    @Test
    fun accessWithItsFeatureOffIsNotShownAsOn() {
        val granted = setOf(Access.CONTACTS, Access.NOTIFICATIONS)
        assertEquals(AccessState(granted = true, on = false, hint = null), state(Access.CONTACTS, granted = granted))
        assertTrue(state(Access.CONTACTS, LauncherSettings(searchContacts = true), granted).on)
        assertFalse(state(Access.NOTIFICATIONS, LauncherSettings(notificationDots = false), granted).on)
    }

    @Test
    fun aFeatureLeftOnWithoutAccessIsNotShownAsOn() {
        assertFalse(state(Access.CONTACTS, LauncherSettings(searchContacts = true)).on)
        assertFalse(state(Access.NOTIFICATIONS).on)
    }

    @Test
    fun hintsBelongToTheirOwnPageAndGoOnceAccessIsGranted() {
        val refused = listOf(Access.NOTIFICATIONS)
        assertEquals(AccessHint.REFUSED, state(Access.NOTIFICATIONS, refused = refused).hint)
        assertNull(state(Access.CONTACTS, refused = refused).hint)
        assertNull(state(Access.NOTIFICATIONS, granted = setOf(Access.NOTIFICATIONS), refused = refused).hint)
        assertEquals(AccessHint.NO_PAGE, state(Access.NOTIFICATIONS, refused = refused, noPage = setOf(Access.NOTIFICATIONS)).hint)
    }

    @Test
    fun theAccessibilityServiceChangesNoSettings() {
        assertEquals(LauncherSettings(), LauncherSettings().withFeature(Access.ACCESSIBILITY))
    }

    @Test
    fun theSampleSearchNarrowsToOnePersonAndClears() {
        assertEquals(listOf("", "a", "al", "ali", ""), listOf(0f, 0.2f, 0.4f, 0.7f, 1f).map(::typedQuery))
        assertEquals(listOf(0, 3, 2, 1), listOf("", "a", "al", "ali").map { matchingNames(it).size })
    }
}
