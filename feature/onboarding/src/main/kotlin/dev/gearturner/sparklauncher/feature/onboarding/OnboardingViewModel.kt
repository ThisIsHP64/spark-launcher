package dev.gearturner.sparklauncher.feature.onboarding

import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.model.HomeMode
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class OnboardingViewModel @Inject constructor(
    private val repository: SettingsRepository,
    // the page survives the process being killed while the user is away in system settings
    private val saved: SavedStateHandle,
    private val system: SystemAccess,
) : ViewModel() {

    val step: StateFlow<OnboardingStep> = saved.getStateFlow(STEP, OnboardingStep.WELCOME)

    /** null until stored settings load */
    val settings: StateFlow<LauncherSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** started right away, because moving between pages reads it without collecting it */
    val steps: StateFlow<List<OnboardingStep>> = repository.settings
        .map(::stepsFor)
        .stateIn(viewModelScope, SharingStarted.Eagerly, stepsFor(LauncherSettings()))

    fun next() {
        steps.value.after(step.value)?.let { saved[STEP] = it }
    }

    /** false when there is no page to go back to, so the caller decides what leaving means */
    fun back(): Boolean {
        val previous = steps.value.before(step.value) ?: return false
        saved[STEP] = previous
        return true
    }

    private val _granted = MutableStateFlow(system.granted())
    val granted: StateFlow<Set<Access>> = _granted

    /** what the user went off to allow and came back without; kept with the page for the same reason */
    val refused: StateFlow<ArrayList<Access>> = saved.getStateFlow(REFUSED, arrayListOf())

    private val _noPage = MutableStateFlow(emptySet<Access>())

    /** what this phone has no system page for */
    val noPage: StateFlow<Set<Access>> = _noPage

    fun settingsPage(access: Access): Intent? = system.settingsPage(access)

    fun appInfo(): Intent = system.appInfo()

    /** the user is about to answer for [access] outside spark, so the next refresh settles it */
    fun leaveFor(access: Access) {
        saved[PENDING] = access
    }

    fun pageMissing(access: Access) {
        saved.remove<Access>(PENDING)
        _noPage.update { it + access }
    }

    /** rereads what android allows, and switches on the feature the user just allowed, never one they did not ask for */
    fun refreshAccess() {
        val now = system.granted()
        _granted.value = now
        val asked = saved.remove<Access>(PENDING) ?: return
        val others = refused.value.filterTo(ArrayList()) { it != asked }
        if (asked in now) turnOn(asked) else others += asked
        saved[REFUSED] = others
    }

    fun turnOn(access: Access) {
        viewModelScope.launch { repository.update { it.withFeature(access) } }
    }

    fun showCounts(on: Boolean) {
        viewModelScope.launch { repository.update { it.copy(notificationCounts = on) } }
    }

    fun chooseHomeMode(mode: HomeMode) {
        viewModelScope.launch { repository.update { it.copy(homeMode = mode) } }
    }

    /** [onSaved] runs once the introduction is recorded as seen, so it cannot come back after leaving */
    fun finish(onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.update { it.copy(onboardingDone = true) }
            onSaved()
        }
    }

    private companion object {
        const val STEP = "step"
        const val PENDING = "pending"
        const val REFUSED = "refused"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
