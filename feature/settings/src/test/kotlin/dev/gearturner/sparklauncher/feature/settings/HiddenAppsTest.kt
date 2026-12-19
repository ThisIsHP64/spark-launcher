package dev.gearturner.sparklauncher.feature.settings

import dev.gearturner.sparklauncher.core.icons.IconPackInfo
import dev.gearturner.sparklauncher.core.model.AppInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.ProfileKind
import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenAppsTest {

    private val collator = Collator.getInstance(Locale.US)

    private fun app(name: String) = AppInfo(AppKey("com.example.$name", "Main", 0), name, isManagedProfile = false, firstInstallTime = 0)

    private fun hidden(app: AppInfo, label: String? = null) = app.key to AppOverride(app.key, hidden = true, customLabel = label)

    @Test
    fun onlyHiddenAppsAreListed() {
        val bank = app("Bank")
        val camera = app("Camera")
        val result = hiddenAppsOf(listOf(bank, camera), mapOf(hidden(bank)), collator)
        assertEquals(listOf(HiddenApp(bank.key, "Bank")), result)
    }

    @Test
    fun aRenamedAppIsListedByItsNewNameAndSortedByIt() {
        val bank = app("Bank")
        val zoo = app("Zoo")
        val result = hiddenAppsOf(listOf(bank, zoo), mapOf(hidden(bank, label = "Wallet"), hidden(zoo, label = "Animals")), collator)
        assertEquals(listOf("Animals", "Wallet"), result.map { it.label })
    }

    @Test
    fun pickersLeaveHiddenAppsOut() {
        val bank = app("Bank")
        val camera = app("Camera")
        val result = pickableAppsOf(listOf(camera, bank), mapOf(hidden(bank)), collator)
        assertEquals(listOf("Camera"), result.map { it.label })
    }

    @Test
    fun overridesThatOnlyRenameDoNotCountAsHidden() {
        val bank = app("Bank")
        val renamedOnly = bank.key to AppOverride(bank.key, hidden = false, customLabel = "Wallet")
        assertTrue(hiddenAppsOf(listOf(bank), mapOf(renamedOnly), collator).isEmpty())
    }

    @Test
    fun anUninstalledAppThatWasHiddenIsLeftOut() {
        val bank = app("Bank")
        val gone = app("Gone")
        val result = hiddenAppsOf(listOf(bank), mapOf(hidden(bank), hidden(gone)), collator)
        assertEquals(listOf(bank.key), result.map { it.key })
    }

    @Test
    fun sortingIgnoresCaseLikeTheDrawer() {
        val apple = app("apple")
        val banana = app("Banana")
        val result = hiddenAppsOf(listOf(banana, apple), mapOf(hidden(apple), hidden(banana)), collator)
        assertEquals(listOf("apple", "Banana"), result.map { it.label })
    }

    @Test
    fun pickersShowAppsByTheNameGiven() {
        val bank = app("Bank")
        val camera = app("Camera")
        val renamed = bank.key to AppOverride(bank.key, customLabel = "Wallet")
        val result = pickableAppsOf(listOf(camera, bank), mapOf(renamed), collator)
        assertEquals(listOf("Camera", "Wallet"), result.map { it.label })
    }

    @Test
    fun theIconPreviewNeverUsesAHiddenApp() {
        val apps = listOf("Alpha", "Bank", "Camera", "Dice").map(::app)
        val result = previewAppsOf(apps, mapOf(hidden(apps[0])), collator, count = 2)
        assertEquals(listOf(apps[1].key, apps[2].key), result)
    }

    @Test
    fun iconPacksThatAreHiddenAppsAreLeftOut() {
        val packs = listOf(IconPackInfo("com.example.Bank", "Bank Icons"), IconPackInfo("com.example.Zed", "Zed"))
        val bank = app("Bank")
        assertEquals(listOf(packs[1]), visiblePacksOf(packs, mapOf(hidden(bank))))
        assertEquals(packs, visiblePacksOf(packs, emptyMap()))
    }

    private fun privateApp(name: String) =
        AppInfo(AppKey("com.example.$name", "Main", 11), name, isManagedProfile = true, firstInstallTime = 0, profileKind = ProfileKind.PRIVATE)

    @Test
    fun privateAppsStayOffTheHiddenAppsPage() {
        val bank = app("Bank")
        val vault = privateApp("Vault")
        assertEquals(listOf(HiddenApp(bank.key, "Bank")), hiddenAppsOf(listOf(bank, vault), mapOf(hidden(bank), hidden(vault)), collator))
    }

    @Test
    fun privateAppsAreNeverOfferedByAPicker() {
        val camera = app("Camera")
        val vault = privateApp("Vault")
        assertEquals(listOf(camera), pickableAppsOf(listOf(camera, vault), emptyMap(), collator))
    }
}
