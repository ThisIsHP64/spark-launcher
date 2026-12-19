package dev.gearturner.sparklauncher.feature.drawer

import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.apps.ProfileState
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.ProfileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTabsTest {

    private fun entry(label: String, work: Boolean = false, hidden: Boolean = false, private: Boolean = false) = DrawerEntry(
        app = AppInfo(
            key = AppKey("com.example.${label.lowercase()}", "Main", if (private) 11 else if (work) 10 else 0),
            label = label,
            isManagedProfile = work || private,
            firstInstallTime = 0,
            profileKind = if (private) ProfileKind.PRIVATE else if (work) ProfileKind.WORK else ProfileKind.PERSONAL,
        ),
        hidden = hidden,
        renamed = false,
    )

    private val chrome = entry("Chrome")
    private val maps = entry("Maps")
    private val workChrome = entry("Chrome", work = true)
    private val slack = entry("Slack", work = true)

    @Test
    fun withoutAWorkProfileEveryAppIsPersonal() {
        val lists = profileLists(listOf(chrome, maps), "")
        assertFalse(lists.hasWorkProfile)
        assertEquals(listOf(chrome, maps), lists.personal)
        assertTrue(lists.work.isEmpty())
    }

    @Test
    fun appsSplitByProfile() {
        val lists = profileLists(listOf(chrome, workChrome, maps, slack), "")
        assertTrue(lists.hasWorkProfile)
        assertEquals(listOf(chrome, maps), lists.personal)
        assertEquals(listOf(workChrome, slack), lists.work)
    }

    @Test
    fun searchFiltersEachTabOnItsOwn() {
        val lists = profileLists(listOf(chrome, workChrome, maps, slack), "chr")
        assertEquals(listOf(chrome), lists.personal)
        assertEquals(listOf(workChrome), lists.work)
    }

    @Test
    fun hidingEveryWorkAppKeepsTheTabs() {
        val lists = profileLists(listOf(chrome, entry("Slack", work = true, hidden = true)), "")
        assertTrue(lists.hasWorkProfile)
        assertTrue(lists.work.isEmpty())
    }

    @Test
    fun topHitComesFromTheSelectedTab() {
        val state = DrawerUiState(
            query = "chr",
            entries = listOf(chrome),
            workEntries = listOf(workChrome),
            tabs = listOf(DrawerTab.PERSONAL, DrawerTab.WORK),
            tab = DrawerTab.WORK,
        )
        assertEquals(TopHit.App(workChrome), state.topHit)
        assertEquals(TopHit.App(chrome), state.copy(tab = DrawerTab.PERSONAL).topHit)
    }

    @Test
    fun turningTabsOffMergesBothProfilesIntoOneList() {
        val lists = profileLists(listOf(chrome, workChrome, maps, slack), "", tabs = false)
        assertFalse(lists.hasWorkProfile)
        assertEquals(listOf(chrome, workChrome, maps, slack), lists.personal)
        assertTrue(lists.work.isEmpty())
    }

    @Test
    fun theWorkAppsSwitchLeadsTheMergedListOnlyWithTabsOff() {
        val work = ProfileState(serial = 10, kind = ProfileKind.WORK, paused = false)
        val merged = DrawerUiState(workProfile = work, tabs = listOf(DrawerTab.PERSONAL))
        assertTrue(merged.workSwitchOnPersonal)
        assertFalse(merged.copy(tabs = listOf(DrawerTab.PERSONAL, DrawerTab.WORK)).workSwitchOnPersonal)
        assertFalse(DrawerUiState().workSwitchOnPersonal)
    }

    @Test
    fun withTabsOffSearchCoversBothProfiles() {
        val lists = profileLists(listOf(chrome, workChrome, maps, slack), "chr", tabs = false)
        assertEquals(setOf(chrome, workChrome), lists.personal.toSet())
    }

    @Test
    fun withTabsOffHiddenAppsStayHidden() {
        val hiddenSlack = entry("Slack", work = true, hidden = true)
        val lists = profileLists(listOf(chrome, hiddenSlack), "", tabs = false)
        assertEquals(listOf(chrome), lists.personal)
    }

    @Test
    fun aStaleWorkTabFallsBackToPersonal() {
        val state = DrawerUiState(entries = listOf(chrome), tab = DrawerTab.WORK)
        assertEquals(listOf(chrome), state.shownEntries)
    }

    private val vault = entry("Vault", private = true)
    private fun privateSpace(locked: Boolean = false, hiddenWhileLocked: Boolean = false) =
        ProfileState(serial = 11, kind = ProfileKind.PRIVATE, paused = locked, hiddenWhileLocked = hiddenWhileLocked)

    @Test
    fun privateAppsGetTheirOwnTabAfterWork() {
        val lists = profileLists(listOf(chrome, slack, vault), "", hasWorkProfile = true, privateSpace = privateSpace())
        assertEquals(listOf(DrawerTab.PERSONAL, DrawerTab.WORK, DrawerTab.PRIVATE), lists.tabs)
        assertEquals(listOf(chrome), lists.personal)
        assertEquals(listOf(slack), lists.work)
        assertEquals(listOf(vault), lists.private)
    }

    @Test
    fun privateSpaceKeepsItsTabWithWorkTabsTurnedOff() {
        val lists = profileLists(listOf(chrome, slack, vault), "", tabs = false, hasWorkProfile = true, privateSpace = privateSpace())
        assertEquals(listOf(DrawerTab.PERSONAL, DrawerTab.PRIVATE), lists.tabs)
        assertEquals(listOf(chrome, slack), lists.personal)
        assertEquals(listOf(vault), lists.private)
    }

    @Test
    fun aLockedSpaceKeepsItsTabButShowsNothing() {
        val lists = profileLists(listOf(chrome, vault), "", privateSpace = privateSpace(locked = true))
        assertEquals(listOf(DrawerTab.PERSONAL, DrawerTab.PRIVATE), lists.tabs)
        assertTrue(lists.private.isEmpty())
    }

    @Test
    fun aSpaceHiddenWhileLockedHasNoTabAndLeaksNowhere() {
        val lists = profileLists(listOf(chrome, vault), "", privateSpace = privateSpace(locked = true, hiddenWhileLocked = true))
        assertEquals(listOf(DrawerTab.PERSONAL), lists.tabs)
        assertEquals(listOf(chrome), lists.personal)
        assertTrue(lists.private.isEmpty())
        val state = DrawerUiState(entries = lists.personal, tabs = lists.tabs, privateProfile = privateSpace(locked = true, hiddenWhileLocked = true))
        assertTrue(state.privateSpaceFindable)
    }

    @Test
    fun hidingAnUnlockedSpaceOnlyMattersWhileLocked() {
        val lists = profileLists(listOf(chrome, vault), "", privateSpace = privateSpace(hiddenWhileLocked = true))
        assertEquals(listOf(DrawerTab.PERSONAL, DrawerTab.PRIVATE), lists.tabs)
        assertEquals(listOf(vault), lists.private)
    }

    @Test
    fun aPausedWorkProfileWithNoAppsListedStillHasItsTab() {
        val lists = profileLists(listOf(chrome), "", hasWorkProfile = true)
        assertEquals(listOf(DrawerTab.PERSONAL, DrawerTab.WORK), lists.tabs)
    }

    @Test
    fun aTabThatWentAwayFallsBackToPersonal() {
        val state = DrawerUiState(entries = listOf(chrome), privateEntries = listOf(vault), tabs = listOf(DrawerTab.PERSONAL), tab = DrawerTab.PRIVATE)
        assertEquals(listOf(chrome), state.shownEntries)
    }

    @Test
    fun appsOfAPausedProfileAreMarked() {
        val marked = markPaused(listOf(chrome, slack), setOf(10L))
        assertFalse(marked[0].paused)
        assertTrue(marked[1].paused)
    }

    @Test
    fun privateSpaceIsFoundOnlyByItsName() {
        assertTrue(namesPrivateSpace("priv", "Private space"))
        assertTrue(namesPrivateSpace("SPACE", "Private space"))
        assertFalse(namesPrivateSpace("pr", "Private space"))
        assertFalse(namesPrivateSpace("chrome", "Private space"))
    }
}
