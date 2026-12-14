package dev.gearturner.sparklauncher.feature.drawer

import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTabsTest {

    private fun entry(label: String, work: Boolean = false, hidden: Boolean = false) = DrawerEntry(
        app = AppInfo(
            key = AppKey("com.example.${label.lowercase()}", "Main", if (work) 10 else 0),
            label = label,
            isManagedProfile = work,
            firstInstallTime = 0,
            isWorkProfile = work,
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
            hasWorkProfile = true,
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
}
