package dev.gearturner.sparklauncher.feature.drawer

import android.content.ActivityNotFoundException
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gearturner.sparklauncher.core.apps.AppsRepository
import dev.gearturner.sparklauncher.core.apps.LaunchRequest
import dev.gearturner.sparklauncher.core.apps.LaunchResult
import dev.gearturner.sparklauncher.core.apps.ShortcutsRepository
import dev.gearturner.sparklauncher.core.data.AppOverridesRepository
import dev.gearturner.sparklauncher.core.data.SettingsRepository
import dev.gearturner.sparklauncher.core.data.labelFor
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppOverride
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest

/** a shortcut result with the app it belongs to, so the row can name and badge its owner */
data class ShortcutHit(val shortcut: AppShortcut, val owner: AppKey?, val appLabel: String?)

/** everything search found beyond apps, which the drawer ranks itself */
data class SearchResults(
    val query: String = "",
    val calculation: String? = null,
    val shortcuts: List<ShortcutHit> = emptyList(),
    val contacts: List<ContactHit> = emptyList(),
    val settings: List<SettingHit> = emptyList(),
) {
    val isEmpty: Boolean get() = calculation == null && shortcuts.isEmpty() && contacts.isEmpty() && settings.isEmpty()
}

/** the package and profile a shortcut belongs to, which is what hiding an app keys on for shortcuts */
internal typealias OwnerKey = Pair<String, Long>

/**
 * a package can have several launcher activities, and shortcuts belong to the package, so hiding any
 * one of them hides the package's shortcuts from search rather than leaking the app through them.
 */
internal fun hiddenOwners(overrides: Map<AppKey, AppOverride>): Set<OwnerKey> =
    overrides.values.filter { it.hidden }.map { it.key.packageName to it.key.userSerial }.toSet()

internal fun withoutHiddenOwners(shortcuts: List<AppShortcut>, hidden: Set<OwnerKey>): List<AppShortcut> =
    if (hidden.isEmpty()) shortcuts else shortcuts.filterNot { (it.key.packageName to it.key.userSerial) in hidden }

/**
 * every source runs on the device. each one is isolated so a failure in one, such as revoked
 * contacts access, leaves the others showing.
 */
@Singleton
class SearchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shortcuts: ShortcutsRepository,
    private val apps: AppsRepository,
    private val settingsRepository: SettingsRepository,
    private val overrides: AppOverridesRepository,
) {
    private val contacts = ContactSearch(context)

    // all shortcuts are read once per search session; a blank query ends the session and drops them
    @Volatile
    private var shortcutCache: List<AppShortcut>? = null

    fun hasContactsPermission(): Boolean = contacts.hasPermission()

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    fun results(query: Flow<String>): Flow<SearchResults> =
        combine(
            // typing fast should not query contacts for every letter, but clearing must be instant
            query.distinctUntilChanged().debounce { if (it.isBlank()) 0L else DEBOUNCE_MS },
            settingsRepository.settings,
            // hiding or renaming an app mid search must take effect at once, not on the next keystroke
            overrides.overrides.map { OwnerNames(hiddenOwners(it), it) }.distinctUntilChanged(),
        ) { q, s, names -> SearchInput(q, s, names) }
            .mapLatest { search(it.query, it.settings, it.names) }
            .flowOn(Dispatchers.IO)

    private class SearchInput(val query: String, val settings: LauncherSettings, val names: OwnerNames)

    /** what search needs from the overrides: who is hidden and what each app is called */
    private data class OwnerNames(val hidden: Set<OwnerKey>, val overrides: Map<AppKey, AppOverride>)

    private suspend fun search(query: String, settings: LauncherSettings, names: OwnerNames): SearchResults {
        if (query.isBlank()) {
            shortcutCache = null
            return SearchResults()
        }
        return SearchResults(
            query = query,
            calculation = guarded("calculator") { Calculator.evaluate(query) },
            shortcuts = if (settings.searchShortcuts) guarded("shortcuts") { searchShortcuts(query, names) }.orEmpty() else emptyList(),
            contacts = if (settings.searchContacts) guarded("contacts") { contacts.search(query) }.orEmpty() else emptyList(),
            settings = if (settings.searchSettings) {
                guarded("settings") { SettingsSearch.search(SettingsSearch.resolve(context.resources), query) }.orEmpty()
            } else {
                emptyList()
            },
        )
    }

    private suspend fun searchShortcuts(query: String, names: OwnerNames): List<ShortcutHit> {
        val all = shortcutCache ?: shortcuts.allLaunchable().also { shortcutCache = it }
        val installed = apps.apps.value.orEmpty()
        val owners = installed.associateBy { it.key.packageName to it.key.userSerial }
        val hits = withoutHiddenOwners(all, names.hidden).map { shortcut ->
            val owner = owners[shortcut.key.packageName to shortcut.key.userSerial]
            // the renamed name is the one the user knows, so it is both shown and searched
            ShortcutHit(shortcut, owner?.key, owner?.let { names.overrides.labelFor(it.key, it.label) })
        }
        // the app name counts as a keyword, so searching "maps" offers that app's shortcuts too
        return rankMatches(
            hits,
            query,
            label = { it.shortcut.shortLabel },
            keywords = { listOfNotNull(it.shortcut.longLabel, it.appLabel) },
        ).take(MAX_SHORTCUTS)
    }

    private inline fun <T> guarded(source: String, block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        Log.w(TAG, "$source search failed", e)
        null
    }

    fun openShortcut(hit: ShortcutHit, request: LaunchRequest = LaunchRequest()): Boolean =
        shortcuts.launch(hit.shortcut.key, request) is LaunchResult.Started

    fun openContact(hit: ContactHit): Boolean = start(Intent(Intent.ACTION_VIEW, hit.lookupUri))

    fun openSetting(hit: SettingHit): Boolean = start(Intent(hit.action))

    /**
     * whether any app takes a web search, so the row is only offered when it leads somewhere. the
     * manifest declares this one action, which is all spark can see; it learns nothing else about them.
     */
    fun canSearchWeb(): Boolean = context.packageManager.resolveActivity(webSearch(""), 0) != null

    /** hands [query] to the user's own search app or browser; spark itself sends nothing anywhere */
    fun searchWeb(query: String): Boolean = query.isNotBlank() && start(webSearch(query.trim()))

    private fun webSearch(query: String): Intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private companion object {
        const val TAG = "SearchRepository"
        const val DEBOUNCE_MS = 100L
        const val MAX_SHORTCUTS = 4
    }
}
