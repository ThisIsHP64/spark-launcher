package dev.gearturner.sparklauncher.feature.workspace

import dev.gearturner.sparklauncher.core.apps.DotKey
import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.CellPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderDotCountTest {

    private fun cell(id: Long, pkg: String) = HomeCell(
        itemId = id,
        app = AppInfo(AppKey(pkg, "$pkg.Main", 0), pkg, isManagedProfile = false, firstInstallTime = 0),
        title = pkg,
        placement = CellPlacement(0, id.toInt(), 0, 1, 1),
    )

    private val mail = DotKey("mail", 0)
    private val chat = DotKey("chat", 0)

    @Test
    fun aFolderAddsUpItsAppsCounts() {
        val children = listOf(cell(1, "mail"), cell(2, "chat"), cell(3, "quiet"))
        assertEquals(7, folderDotCount(children, setOf(mail, chat), mapOf(mail to 4, chat to 3)))
    }

    @Test
    fun anAppInTheFolderTwiceCountsOnce() {
        assertEquals(4, folderDotCount(listOf(cell(1, "mail"), cell(2, "mail")), setOf(mail), mapOf(mail to 4)))
    }

    @Test
    fun countsOffOrNothingWaitingKeepsThePlainDot() {
        assertNull(folderDotCount(listOf(cell(1, "mail")), setOf(mail), null))
        assertNull(folderDotCount(listOf(cell(1, "quiet")), emptySet(), emptyMap()))
    }
}
