package dev.gearturner.sparklauncher.feature.onboarding

import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private class MemoryStore(initial: LauncherSettings) : DataStore<LauncherSettings> {
        override val data = MutableStateFlow(initial)
        override suspend fun updateData(transform: suspend (t: LauncherSettings) -> LauncherSettings): LauncherSettings =
            transform(data.value).also { data.value = it }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeAccess(var allowed: Set<Access> = emptySet()) : SystemAccess {
        override fun granted(): Set<Access> = allowed
        override fun settingsPage(access: Access): Intent? = null
        override fun appInfo(): Intent = Intent()
    }

    private fun viewModel(store: MemoryStore, saved: SavedStateHandle = SavedStateHandle(), system: SystemAccess = FakeAccess()) =
        OnboardingViewModel(SettingsRepository(store), saved, system)

    @Test
    fun finishingIsRememberedBeforeLeaving() {
        val store = MemoryStore(LauncherSettings())
        var doneWhenLeaving = false
        viewModel(store).finish { doneWhenLeaving = store.data.value.onboardingDone }
        assertTrue(doneWhenLeaving)
    }

    @Test
    fun finishingAfterAnUpdateKeepsEverythingElse() {
        val before = LauncherSettings(homeMode = HomeMode.HOME_ONLY, homeColumns = 6, notificationDots = false, defaultLayoutApplied = true)
        val store = MemoryStore(before)
        viewModel(store).finish {}
        assertEquals(before.copy(onboardingDone = true), store.data.value)
    }

    @Test
    fun pagingThroughAReplayChangesNoSettings() {
        val before = LauncherSettings(homeMode = HomeMode.HOME_ONLY, defaultLayoutApplied = true, onboardingDone = true)
        val store = MemoryStore(before)
        val model = viewModel(store)
        repeat(OnboardingStep.entries.size) { model.next() }
        model.finish {}
        assertEquals(OnboardingStep.DONE, model.step.value)
        assertEquals(before, store.data.value)
    }

    @Test
    fun allowingContactsTurnsOnOnlyContacts() {
        val store = MemoryStore(LauncherSettings())
        val system = FakeAccess()
        val model = viewModel(store, system = system)
        model.leaveFor(Access.CONTACTS)
        system.allowed = setOf(Access.CONTACTS, Access.NOTIFICATIONS)
        model.refreshAccess()
        assertEquals(LauncherSettings(searchContacts = true), store.data.value)
        assertTrue(model.refused.value.isEmpty())
    }

    @Test
    fun countsAreChosenApartFromNotificationAccess() {
        val store = MemoryStore(LauncherSettings())
        val model = viewModel(store)
        model.showCounts(true)
        assertEquals(LauncherSettings(notificationCounts = true), store.data.value)
        model.showCounts(false)
        assertEquals(LauncherSettings(), store.data.value)
    }

    @Test
    fun refusingChangesNothingAndIsRemembered() {
        val store = MemoryStore(LauncherSettings())
        val saved = SavedStateHandle()
        val model = viewModel(store, saved)
        model.leaveFor(Access.CONTACTS)
        // the process can be killed while the user is away
        val returned = viewModel(store, saved)
        returned.refreshAccess()
        returned.refreshAccess()
        assertEquals(LauncherSettings(), store.data.value)
        assertEquals(listOf(Access.CONTACTS), returned.refused.value)
    }

    @Test
    fun accessGrantedLongAgoNeverSwitchesAFeatureBackOn() {
        val before = LauncherSettings(notificationDots = false, searchContacts = false)
        val store = MemoryStore(before)
        viewModel(store, system = FakeAccess(Access.entries.toSet())).refreshAccess()
        assertEquals(before, store.data.value)
    }

    @Test
    fun aMissingPageIsNotMistakenForARefusal() {
        val model = viewModel(MemoryStore(LauncherSettings()))
        model.leaveFor(Access.NOTIFICATIONS)
        model.pageMissing(Access.NOTIFICATIONS)
        model.refreshAccess()
        assertEquals(setOf(Access.NOTIFICATIONS), model.noPage.value)
        assertTrue(model.refused.value.isEmpty())
    }

    @Test
    fun choosingALayoutChangesOnlyTheLayout() {
        val store = MemoryStore(LauncherSettings())
        viewModel(store).chooseHomeMode(HomeMode.HOME_ONLY)
        assertEquals(LauncherSettings(homeMode = HomeMode.HOME_ONLY), store.data.value)
    }

    @Test
    fun thePageSurvivesTheProcessBeingKilled() {
        val saved = SavedStateHandle()
        val store = MemoryStore(LauncherSettings())
        viewModel(store, saved).next()
        assertEquals(OnboardingStep.LAYOUT, viewModel(store, saved).step.value)
    }

    @Test
    fun backOnTheFirstPageLeavesTheDecisionToTheCaller() {
        val model = viewModel(MemoryStore(LauncherSettings()))
        assertFalse(model.back())
        model.next()
        assertTrue(model.back())
        assertEquals(OnboardingStep.WELCOME, model.step.value)
    }
}
