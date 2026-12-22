package dev.gearturner.sparklauncher.feature.workspace

import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.ShortcutKey
import dev.gearturner.sparklauncher.core.model.SwipeTarget
import dev.gearturner.sparklauncher.core.model.CellPlacement
import dev.gearturner.sparklauncher.core.model.Container
import dev.gearturner.sparklauncher.core.model.ItemType
import dev.gearturner.sparklauncher.core.model.GridProfile
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import dev.gearturner.sparklauncher.core.model.ProfileKind
import dev.gearturner.sparklauncher.core.model.WorkspaceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildStateTest {

    private fun key(name: String) = AppKey("com.example.$name", "Main", 0)
    private fun info(name: String) = AppInfo(key(name), name, isManagedProfile = false, firstInstallTime = 0)
    private fun item(id: Long, name: String, container: Container, placement: CellPlacement, title: String? = null) =
        WorkspaceItem(id, ItemType.APP, container, placement, key(name), title)

    @Test
    fun missingAppsAreHiddenNotShown() {
        val items = listOf(
            item(1, "here", Container.Desktop, CellPlacement(0, 0, 0)),
            item(2, "uninstalled", Container.Desktop, CellPlacement(0, 1, 0)),
        )
        val state = buildState(items, listOf(info("here")), LauncherSettings())
        assertEquals(listOf(1L), state.pages.single().map { it.itemId })
    }

    @Test
    fun itemsAreGroupedIntoPagesAndDockIsOrderedBySlot() {
        val items = listOf(
            item(1, "a", Container.Desktop, CellPlacement(1, 0, 0)),
            item(2, "b", Container.Dock, CellPlacement(0, 2, 0)),
            item(3, "c", Container.Dock, CellPlacement(0, 0, 0)),
        )
        val state = buildState(items, listOf(info("a"), info("b"), info("c")), LauncherSettings())
        assertEquals(2, state.pages.size)
        assertEquals(emptyList<HomeTile>(), state.pages[0])
        assertEquals(listOf(3L, 2L), state.dock.map { it.itemId })
    }

    @Test
    fun itemsOutsideTheCurrentGridAreHidden() {
        // placements are in half cells, so column 8 is just past a 4 column grid
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 8, 0, 2, 2)))
        val state = buildState(items, listOf(info("a")), LauncherSettings(homeColumns = 4))
        assertEquals(0, state.pages.single().size)
    }

    @Test
    fun theGridGivenDecidesWhatFitsNotTheCompactSettings() {
        // column 10 in half cells is the sixth column: past a phone's four, inside a tablet's six
        val items = listOf(
            item(1, "a", Container.Desktop, CellPlacement(0, 10, 0, 2, 2)),
            item(2, "b", Container.Dock, CellPlacement(0, 5, 0)),
        )
        val settings = LauncherSettings(homeColumns = 4, dockSlots = 4)
        val large = GridProfile(homeColumns = 6, homeRows = 5, dockSlots = 6, drawerColumns = 6)
        val state = buildState(items, listOf(info("a"), info("b")), settings, grid = large)
        assertEquals(listOf(1L), state.pages.single().map { it.itemId })
        assertEquals(listOf(2L), state.dock.map { it.itemId })
        assertEquals(large, state.grid)

        val compact = buildState(items, listOf(info("a"), info("b")), settings)
        assertEquals(0, compact.pages.single().size)
        assertEquals(0, compact.dock.size)
    }

    @Test
    fun itemsInTheLastColumnAndRowStayVisible() {
        val items = listOf(
            item(1, "a", Container.Desktop, CellPlacement(0, 6, 8, 2, 2)),
            item(2, "b", Container.Desktop, CellPlacement(0, 5, 3, 2, 2)),
        )
        val state = buildState(items, listOf(info("a"), info("b")), LauncherSettings(homeColumns = 4, homeRows = 5))
        assertEquals(listOf(1L, 2L), state.pages.single().map { it.itemId })
    }

    @Test
    fun anAppIconShowsTheAppsNameNotATitleLeftOnTheTile() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0), title = "Work"))
        val plain = buildState(items, listOf(info("a")), LauncherSettings())
        assertEquals("a", cellOf(plain).title)
        assertEquals(false, cellOf(plain).renamed)

        val overrides = mapOf(key("a") to AppOverride(key("a"), customLabel = "Chat"))
        val renamed = buildState(items, listOf(info("a")), LauncherSettings(), appOverrides = overrides)
        assertEquals("Chat", cellOf(renamed).title)
    }

    @Test
    fun foldersCollectTheirChildrenInOrderAndHideWhenEmpty() {
        val items = listOf(
            WorkspaceItem(5, ItemType.FOLDER, Container.Desktop, CellPlacement(0, 0, 0), app = null, customTitle = "Games"),
            item(1, "b", Container.Folder(5), CellPlacement(0, 1, 0)),
            item(2, "a", Container.Folder(5), CellPlacement(0, 0, 0)),
            WorkspaceItem(6, ItemType.FOLDER, Container.Desktop, CellPlacement(0, 1, 0), app = null),
            item(3, "gone", Container.Folder(6), CellPlacement(0, 0, 0)),
        )
        val state = buildState(items, listOf(info("a"), info("b")), LauncherSettings())
        val folder = state.pages.single().single() as FolderTile
        assertEquals("Games", folder.name)
        assertEquals(listOf(2L, 1L), folder.children.map { it.itemId })
    }

    private fun cellOf(state: HomeUiState) = state.pages.single().single() as HomeCell

    @Test
    fun swipeTargetsReachTheCellWithTheirLabels() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val shortcutKey = ShortcutKey("com.example.maps", "home", 0)
        val overrides = mapOf(
            key("a") to AppOverride(
                key("a"),
                swipeUp = SwipeTarget.App(key("b")),
                swipeDown = SwipeTarget.Shortcut(shortcutKey),
            ),
        )
        val pinned = mapOf(shortcutKey to AppShortcut(shortcutKey, "Go home", null, 0, true))
        val state = buildState(items, listOf(info("a"), info("b")), LauncherSettings(), pinned, overrides)
        val cell = cellOf(state)
        assertEquals("b", cell.swipeUp?.label)
        assertEquals("Go home", cell.swipeDown?.label)
    }

    @Test
    fun swipeTargetsWhoseAppOrShortcutIsGoneAreDropped() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val overrides = mapOf(
            key("a") to AppOverride(
                key("a"),
                swipeUp = SwipeTarget.App(key("uninstalled")),
                swipeDown = SwipeTarget.Shortcut(ShortcutKey("com.example.maps", "deleted", 0)),
            ),
        )
        val state = buildState(items, listOf(info("a")), LauncherSettings(), emptyMap(), overrides)
        assertNull(cellOf(state).swipeUp)
        assertNull(cellOf(state).swipeDown)
    }

    @Test
    fun shortcutSwipeIsTrustedWhileShortcutAccessIsUnknown() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val target = SwipeTarget.Shortcut(ShortcutKey("com.example.maps", "home", 0))
        val overrides = mapOf(key("a") to AppOverride(key("a"), swipeUp = target))
        val state = buildState(items, listOf(info("a")), LauncherSettings(), pinned = null, appOverrides = overrides)
        assertEquals(target, cellOf(state).swipeUp?.target)
    }

    @Test
    fun appsWithoutOverridesHaveNoSwipes() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val cell = cellOf(buildState(items, listOf(info("a")), LauncherSettings()))
        assertNull(cell.swipeUp)
        assertNull(cell.swipeDown)
    }

    @Test
    fun anAppRenamedAnywhereShowsThatNameOnHomeAndInItsMenus() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val overrides = mapOf(key("a") to AppOverride(key("a"), customLabel = "Chat"))
        val cell = cellOf(buildState(items, listOf(info("a")), LauncherSettings(), appOverrides = overrides))
        assertEquals("Chat", cell.title)
        assertEquals("Chat", cell.app.label)
        assertEquals(true, cell.renamed)
    }

    @Test
    fun anAppWithNoNameGivenIsNotMarkedRenamed() {
        val items = listOf(item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)))
        val cell = cellOf(buildState(items, listOf(info("a")), LauncherSettings()))
        assertEquals("a", cell.title)
        assertEquals(false, cell.renamed)
    }

    @Test
    fun privateAppsNeverShowOnHome() {
        val secret = AppInfo(AppKey("com.example.secret", "Main", 11), "secret", isManagedProfile = true, firstInstallTime = 0, profileKind = ProfileKind.PRIVATE)
        val items = listOf(
            item(1, "here", Container.Desktop, CellPlacement(0, 0, 0)),
            WorkspaceItem(2, ItemType.APP, Container.Desktop, CellPlacement(0, 1, 0), secret.key, null),
        )
        val state = buildState(items, listOf(info("here"), secret), LauncherSettings())
        assertEquals(listOf(1L), state.pages.single().map { it.itemId })
    }

    @Test
    fun appsOfAPausedProfileAreMarkedPaused() {
        val mail = AppInfo(AppKey("com.example.mail", "Main", 10), "mail", isManagedProfile = true, firstInstallTime = 0, profileKind = ProfileKind.WORK)
        val items = listOf(
            item(1, "here", Container.Desktop, CellPlacement(0, 0, 0)),
            WorkspaceItem(2, ItemType.APP, Container.Desktop, CellPlacement(0, 1, 0), mail.key, null),
        )
        val cells = buildState(items, listOf(info("here"), mail), LauncherSettings(), pausedSerials = setOf(10L)).pages.single().filterIsInstance<HomeCell>()
        assertFalse(cells.first { it.itemId == 1L }.paused)
        assertTrue(cells.first { it.itemId == 2L }.paused)
    }

    @Test
    fun anItemIsShownOnAnyPageInTheDockOrInsideAFolder() {
        fun cell(id: Long) = HomeCell(id, info("a$id"), "a$id", CellPlacement(0, 0, 0))
        fun folder(id: Long, vararg children: HomeCell) = FolderTile(id, null, CellPlacement(0, 0, 0), children.toList())
        val state = HomeUiState(
            loading = false,
            pages = listOf(listOf(cell(1)), listOf(folder(2, cell(3)))),
            dock = listOf(cell(4), folder(5, cell(6))),
        )
        (1L..6L).forEach { assertTrue("item $it", state.shows(it)) }
        assertFalse(state.shows(7))
    }

    @Test
    fun aRemovedItemIsNoLongerShownWhileTheOthersStay() {
        val items = listOf(
            item(1, "a", Container.Desktop, CellPlacement(0, 0, 0)),
            item(2, "b", Container.Desktop, CellPlacement(0, 2, 0)),
        )
        val installed = listOf(info("a"), info("b"))
        assertTrue(buildState(items, installed, LauncherSettings()).shows(1))
        val after = buildState(items.filter { it.id != 1L }, installed, LauncherSettings())
        assertFalse(after.shows(1))
        assertTrue(after.shows(2))
    }
}
