package dev.gearturner.sparklauncher.feature.widgets

import android.appwidget.AppWidgetProviderInfo
import dev.gearturner.sparklauncher.core.model.AppKey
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
}
