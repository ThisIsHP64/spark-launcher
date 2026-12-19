package dev.gearturner.sparklauncher.core.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.ShortcutKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuGroupingTest {

    // grouping never looks at the glyph, so one empty vector stands in for every action's icon
    private val glyph = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).build()
    private val shortcut = AppShortcut(ShortcutKey("com.a", "s", 0), "Short", null, 0, true)
    private val info = MenuAction("Info", glyph) {}
    private val remove = MenuAction("Remove", glyph, MenuGroup.Destructive) {}

    @Test
    fun groupsRunShortcutsThenActionsThenDestructive() {
        val groups = groupMenu(listOf(shortcut), listOf(remove, info))
        assertEquals(3, groups.size)
        assertEquals(listOf(MenuEntry.Shortcut(shortcut)), groups[0])
        assertEquals(listOf(MenuEntry.Action(info)), groups[1])
        assertEquals(listOf(MenuEntry.Action(remove)), groups[2])
    }

    @Test
    fun emptyGroupsAreDroppedSoShapesMatchWhatIsShown() {
        assertEquals(1, groupMenu(emptyList(), listOf(info)).size)
        assertEquals(2, groupMenu(emptyList(), listOf(info, remove)).size)
        assertTrue(groupMenu(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun actionOrderIsKeptWithinAGroup() {
        val second = MenuAction("Second", glyph) {}
        assertEquals(listOf(MenuEntry.Action(info), MenuEntry.Action(second)), groupMenu(emptyList(), listOf(info, second)).single())
    }
}
