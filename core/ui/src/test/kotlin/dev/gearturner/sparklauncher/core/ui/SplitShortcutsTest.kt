package dev.gearturner.sparklauncher.core.ui

import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.ShortcutKey
import dev.gearturner.sparklauncher.core.model.SwipeTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitShortcutsTest {

    private fun key(id: String) = ShortcutKey("com.example", id, 0)
    private fun shortcut(id: String, enabled: Boolean = true, labelled: Boolean = true) =
        AppShortcut(key(id), id, null, 0, enabled, labelled)

    @Test
    fun pinnedShortcutsAreListedOnceAsPinned() {
        val menu = shortcut("compose")
        val site = shortcut("site")
        val result = splitShortcuts(listOf(menu, site), listOf(site), emptySet())
        assertEquals(listOf(menu), result.appShortcuts)
        assertEquals(listOf(site), result.pinned)
    }

    @Test
    fun pinnedShortcutsAlreadyOnHomeAreHiddenUnlessSelected() {
        val onHome = shortcut("home")
        val spare = shortcut("spare")
        val result = splitShortcuts(emptyList(), listOf(onHome, spare), setOf(onHome.key))
        assertEquals(listOf(spare), result.pinnedFor(null))
        assertEquals(listOf(onHome, spare), result.pinnedFor(onHome.key))
    }

    @Test
    fun unlabelledAndDisabledPinnedShortcutsAreLeftOut() {
        val good = shortcut("good")
        val result = splitShortcuts(
            emptyList(),
            listOf(good, shortcut("blank", labelled = false), shortcut("off", enabled = false)),
            emptySet(),
        )
        assertEquals(listOf(good), result.pinnedFor(null))
    }

    @Test
    fun noPinnedShortcutsLeavesEveryAppShortcut() {
        val all = listOf(shortcut("a"), shortcut("b"))
        val result = splitShortcuts(all, emptyList(), emptySet())
        assertEquals(all, result.appShortcuts)
        assertEquals(emptyList<AppShortcut>(), result.pinned)
    }

    @Test
    fun hiddenAppsShortcutsAreLeftOutOfBothGroups() {
        val menu = shortcut("compose")
        val site = shortcut("site")
        val other = AppShortcut(ShortcutKey("com.other", "x", 0), "x", null, 0, true, true)
        val result = splitShortcuts(listOf(menu, site, other), listOf(site), emptySet(), setOf("com.example" to 0L))
        assertEquals(listOf(other), result.appShortcuts)
        assertEquals(emptyList<AppShortcut>(), result.pinned)
    }

    @Test
    fun aSwipeToAHiddenAppOrItsShortcutResolvesToNothing() {
        val bank = AppKey("com.bank", "com.bank.Main", 0)
        val apps = mapOf(bank to AppInfo(bank, "Bank", isManagedProfile = false, firstInstallTime = 0))
        val pinnedShortcut = AppShortcut(ShortcutKey("com.bank", "pay", 0), "Pay", null, 0, true, true)
        val pinned = mapOf(pinnedShortcut.key to pinnedShortcut)
        val shown = emptyMap<AppKey, AppOverride>()
        val hidden = mapOf(bank to AppOverride(bank, hidden = true))

        assertEquals("Bank", resolveSwipe(SwipeTarget.App(bank), apps, shown, pinned)?.label)
        assertEquals("Pay", resolveSwipe(SwipeTarget.Shortcut(pinnedShortcut.key), apps, shown, pinned)?.label)
        assertNull(resolveSwipe(SwipeTarget.App(bank), apps, hidden, pinned))
        assertNull(resolveSwipe(SwipeTarget.Shortcut(pinnedShortcut.key), apps, hidden, pinned))
    }
}
