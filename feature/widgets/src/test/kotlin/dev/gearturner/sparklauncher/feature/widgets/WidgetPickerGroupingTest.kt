package dev.gearturner.sparklauncher.feature.widgets

import dev.gearturner.sparklauncher.core.model.AppInfo
import android.appwidget.AppWidgetProviderInfo
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.WidgetSizeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPickerGroupingTest {

    private fun widget(
        packageName: String,
        label: String,
        userSerial: Long = 0,
        hidden: Boolean = false,
        creates: Boolean = false,
    ) = WidgetProvider(
        key = AppKey(packageName, "$packageName.$label", userSerial),
        info = AppWidgetProviderInfo(),
        label = label,
        description = null,
        sizeSpec = WidgetSizeSpec(minWidthDp = 100f, minHeightDp = 100f),
        needsConfiguration = creates,
        reconfigurable = false,
        hiddenFromPicker = hidden,
        creates = creates,
    )

    private val clock = widget("com.example.clock", "Clock")
    private val creator = widget(GEMINI_WIDGET_PACKAGE, "Create My Widget", hidden = true, creates = true)
    private val hiddenOnly = widget("com.example.secret", "Secret", hidden = true)

    @Test
    fun hiddenWidgetsAreLeftOutOfTheRegularList() {
        val groups = groupWidgets(listOf(clock, creator, hiddenOnly), emptyList(), query = "", packageFilter = null)

        assertEquals(listOf(listOf(clock)), groups.map { it.widgets })
    }

    @Test
    fun onlyWidgetsWithACreateScreenBecomeCreateEntries() {
        val entries = createEntries(listOf(clock, creator, hiddenOnly), query = "", packageFilter = null)

        assertEquals(listOf(creator), entries)
    }

    @Test
    fun otherAppsWithACreateScreenGetNoEntry() {
        val other = widget("com.example.create", "Make A Widget", hidden = true, creates = true)

        val entries = createEntries(listOf(creator, other), query = "", packageFilter = null)

        assertEquals(listOf(creator), entries)
    }

    @Test
    fun createEntriesFollowTheSearch() {
        val providers = listOf(clock, creator)

        assertEquals(listOf(creator), createEntries(providers, query = "  my WIDGET ", packageFilter = null))
        assertTrue(createEntries(providers, query = "clock", packageFilter = null).isEmpty())
    }

    @Test
    fun createEntriesFollowTheAppFilter() {
        val providers = listOf(clock, creator)

        assertEquals(listOf(creator), createEntries(providers, query = "", packageFilter = GEMINI_WIDGET_PACKAGE))
        assertTrue(createEntries(providers, query = "", packageFilter = "com.example.clock").isEmpty())
    }

    @Test
    fun anAppInSeveralProfilesGetsOneCreateEntry() {
        val workCopy = widget(GEMINI_WIDGET_PACKAGE, "Create My Widget", userSerial = 10, hidden = true, creates = true)

        val entries = createEntries(listOf(creator, workCopy), query = "", packageFilter = null)

        assertEquals(listOf(creator), entries)
    }

    @Test
    fun contentIsTaggedWithTheFilterAndSearchItWasBuiltFor() {
        val weather = widget("com.example.weather", "Forecast")
        val providers = listOf(clock, weather, creator)

        val filtered = pickerContent(providers, emptyList(), query = "", packageFilter = "com.example.weather")
        assertEquals("com.example.weather", filtered.packageFilter)
        assertEquals("", filtered.query)
        assertEquals(listOf(listOf(weather)), filtered.groups.map { it.widgets })
        assertTrue(filtered.creators.isEmpty())

        val searched = pickerContent(providers, emptyList(), query = "clo", packageFilter = null)
        assertEquals(null, searched.packageFilter)
        assertEquals("clo", searched.query)
        assertEquals(listOf(listOf(clock)), searched.groups.map { it.widgets })
    }

    @Test
    fun theFullListCarriesADifferentTagFromAFilteredOne() {
        // the picker scrolls to the top exactly when this tag changes, as it does on reopening
        val providers = listOf(clock, widget("com.example.weather", "Forecast"))
        val filtered = pickerContent(providers, emptyList(), query = "", packageFilter = "com.example.weather")
        val full = pickerContent(providers, emptyList(), query = "", packageFilter = null)
        val reinstalled = pickerContent(providers + widget("com.example.notes", "Note"), emptyList(), query = "", packageFilter = null)

        assertTrue(filtered.packageFilter to filtered.query != full.packageFilter to full.query)
        assertEquals(full.packageFilter to full.query, reinstalled.packageFilter to reinstalled.query)
    }

    @Test
    fun anyHiddenActivityHidesItsPackageInThatProfileOnly() {
        val overrides = mapOf(
            AppKey("com.example.clock", "com.example.clock.Main", 0) to
                AppOverride(AppKey("com.example.clock", "com.example.clock.Main", 0), hidden = true),
            AppKey("com.example.notes", "com.example.notes.Main", 0) to
                AppOverride(AppKey("com.example.notes", "com.example.notes.Main", 0), customLabel = "Jot"),
        )

        assertEquals(setOf("com.example.clock" to 0L), hiddenOwners(overrides))
    }

    @Test
    fun hiddenAppsLoseTheirWidgetsButOtherProfilesKeepThem() {
        val workClock = widget("com.example.clock", "Clock", userSerial = 10)
        val weather = widget("com.example.weather", "Forecast")

        val content = pickerContent(
            listOf(clock, workClock, weather),
            emptyList(),
            query = "",
            packageFilter = null,
            hiddenOwners = setOf("com.example.clock" to 0L),
        )

        assertEquals(setOf(workClock, weather), content.groups.flatMap { it.widgets }.toSet())
    }

    @Test
    fun aHiddenAppLosesItsCreateEntry() {
        val content = pickerContent(
            listOf(clock, creator),
            emptyList(),
            query = "",
            packageFilter = null,
            hiddenOwners = setOf(GEMINI_WIDGET_PACKAGE to 0L),
        )

        assertTrue(content.creators.isEmpty())
        assertEquals(listOf(listOf(clock)), content.groups.map { it.widgets })
    }

    @Test
    fun groupsAreHeadedAndSortedByTheNameGiven() {
        val weather = widget("com.example.weather", "Forecast")
        val labels = listOf(
            AppKey("com.example.clock", "com.example.clock.Main", 0) to "Zulu Time",
            AppKey("com.example.weather", "com.example.weather.Main", 0) to "Weather",
        )

        val groups = pickerContent(listOf(clock, weather), labels, query = "zulu", packageFilter = null).groups
        assertEquals(listOf("Zulu Time"), groups.map { it.appLabel })

        val all = pickerContent(listOf(clock, weather), labels, query = "", packageFilter = null).groups
        assertEquals(listOf("Weather", "Zulu Time"), all.map { it.appLabel })
    }

    @Test
    fun widgetsNamedAfterARenamedAppTakeTheNewName() {
        val unnamed = widget("com.openai.chatgpt", "ChatGPT")
        val named = widget("com.openai.chatgpt", "Voice")
        val renames = mapOf(("com.openai.chatgpt" to 0L) to Rename("ChatGPT", "Chat"))

        val content = pickerContent(listOf(unnamed, named, clock), emptyList(), query = "", packageFilter = null, renames = renames)

        val labels = content.groups.flatMap { it.widgets }.map { it.label }.toSet()
        assertEquals(setOf("Chat", "Voice", "Clock"), labels)
    }

    @Test
    fun aRenamedWidgetIsFoundByItsNewName() {
        val unnamed = widget("com.openai.chatgpt", "ChatGPT")
        val renames = mapOf(("com.openai.chatgpt" to 0L) to Rename("ChatGPT", "Chat"))

        val found = pickerContent(listOf(unnamed, clock), emptyList(), query = "chat", packageFilter = null, renames = renames)
        assertEquals(listOf("Chat"), found.groups.flatMap { it.widgets }.map { it.label })
        val missed = pickerContent(listOf(unnamed, clock), emptyList(), query = "gpt", packageFilter = null, renames = renames)
        assertTrue(missed.groups.isEmpty())
    }

    @Test
    fun onlyRenamedAppsInTheSameProfileAreCounted() {
        val personal = AppInfo(AppKey("com.openai.chatgpt", "Main", 0), "ChatGPT", isManagedProfile = false, firstInstallTime = 0)
        val work = AppInfo(AppKey("com.openai.chatgpt", "Main", 10), "ChatGPT", isManagedProfile = true, firstInstallTime = 0)
        val overrides = mapOf(personal.key to AppOverride(personal.key, customLabel = "Chat"))

        assertEquals(
            mapOf(("com.openai.chatgpt" to 0L) to Rename("ChatGPT", "Chat")),
            renamedOwners(listOf(personal, work), overrides),
        )
    }
}
