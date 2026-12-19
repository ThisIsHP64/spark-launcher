package dev.gearturner.sparklauncher.core.apps

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gearturner.sparklauncher.core.apps.di.ApplicationScope
import dev.gearturner.sparklauncher.core.model.ProfileKind
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** one profile beside the main user, as the drawer needs it */
data class ProfileState(
    val serial: Long,
    val kind: ProfileKind,
    /** quiet mode: a paused work profile, or a locked private space */
    val paused: Boolean,
    /** the user asked the system to hide private space entirely while it is locked */
    val hiddenWhileLocked: Boolean = false,
)

/** what came of asking the system to pause, unpause, lock, or unlock a profile */
sealed interface ProfileToggleResult {
    data object Done : ProfileToggleResult

    /** the system is showing its own credential prompt, and the change follows once the user passes it */
    data object NeedsCredential : ProfileToggleResult

    data class Failed(val reason: Throwable) : ProfileToggleResult
}

/** the [ProfileState] of [kind], if the user has such a profile */
fun List<ProfileState>.ofKind(kind: ProfileKind): ProfileState? = firstOrNull { it.kind == kind }

/** serials whose apps cannot open right now, because their profile is paused or locked */
fun List<ProfileState>.pausedSerials(): Set<Long> = filter { it.paused }.mapTo(HashSet()) { it.serial }

/**
 * the profiles beside the main user and whether each is paused. a default launcher may switch quiet
 * mode itself without any permission, which is how work pause and the private space lock work here.
 */
@Singleton
class ProfilesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
    @ApplicationScope scope: CoroutineScope,
) {
    val profiles: StateFlow<List<ProfileState>> = profileSignals(context)
        .conflate()
        .map { load() }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /**
     * android 15 can name a profile's type. older versions only ever show a launcher the main user and
     * managed profiles, so there any other profile is the work profile.
     */
    fun kindOf(user: UserHandle): ProfileKind {
        if (user == Process.myUserHandle()) return ProfileKind.PERSONAL
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return ProfileKind.WORK
        return try {
            when (launcherApps.getLauncherUserInfo(user)?.userType) {
                UserManager.USER_TYPE_PROFILE_PRIVATE -> ProfileKind.PRIVATE
                // clone profiles and unknown future types sort with work, as they did before private space
                else -> ProfileKind.WORK
            }
        } catch (e: SecurityException) {
            // a profile removed mid load still gets sorted somewhere rather than failing the whole list
            Log.w(TAG, "could not read a profile's type", e)
            ProfileKind.WORK
        }
    }

    fun isPaused(user: UserHandle): Boolean = try {
        userManager.isQuietModeEnabled(user)
    } catch (e: RuntimeException) {
        Log.w(TAG, "could not read a profile's quiet mode", e)
        false
    }

    /**
     * pauses or unpauses the profile with [serial]. turning quiet mode off can need the user's
     * credential, which the system then asks for in its own screen.
     */
    fun setPaused(serial: Long, paused: Boolean): ProfileToggleResult {
        val user = userManager.getUserForSerialNumber(serial)
            ?: return ProfileToggleResult.Failed(IllegalStateException("profile is gone"))
        return try {
            if (userManager.requestQuietModeEnabled(paused, user)) ProfileToggleResult.Done else ProfileToggleResult.NeedsCredential
        } catch (e: SecurityException) {
            // only the foreground default launcher may do this, so spark running as a plain app lands here
            Log.w(TAG, "quiet mode change refused", e)
            ProfileToggleResult.Failed(e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "quiet mode change on a non profile", e)
            ProfileToggleResult.Failed(e)
        }
    }

    /** whether the system offers a private space settings screen to open, which needs android 16 */
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.BAKLAVA)
    val hasPrivateSpaceSettings: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    fun openPrivateSpaceSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return send(runCatching { launcherApps.privateSpaceSettingsIntent }.getOrNull())
    }

    /** opens the store the private space installs from, so new apps land inside it */
    fun openPrivateSpaceInstall(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        val user = privateUser() ?: return false
        return send(runCatching { launcherApps.getAppMarketActivityIntent(null, user) }.getOrNull())
    }

    private fun privateUser(): UserHandle? =
        launcherApps.profiles.firstOrNull { kindOf(it) == ProfileKind.PRIVATE }

    private fun send(sender: IntentSender?): Boolean {
        if (sender == null) return false
        return try {
            context.startIntentSender(sender, null, Intent.FLAG_ACTIVITY_NEW_TASK, Intent.FLAG_ACTIVITY_NEW_TASK, 0, senderOptions())
            true
        } catch (e: IntentSender.SendIntentException) {
            Log.w(TAG, "could not open a private space screen", e)
            false
        } catch (e: RuntimeException) {
            Log.w(TAG, "could not open a private space screen", e)
            false
        }
    }

    /**
     * these senders come from the system, which may not start screens from the background itself, so
     * spark lends its own right to start one while it is visible. without this the system drops them.
     */
    private fun senderOptions(): Bundle? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE)
            .toBundle()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> legacySenderOptions()
        else -> null
    }

    // android 14 and 15 have only the broader mode, which android 16 replaced with the visible only one above
    @Suppress("DEPRECATION")
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun legacySenderOptions(): Bundle = ActivityOptions.makeBasic()
        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        .toBundle()

    private fun load(): List<ProfileState> {
        val myUser = Process.myUserHandle()
        return launcherApps.profiles.filter { it != myUser }.map { user ->
            val kind = kindOf(user)
            ProfileState(
                serial = userManager.getSerialNumberForUser(user),
                kind = kind,
                paused = isPaused(user),
                hiddenWhileLocked = kind == ProfileKind.PRIVATE && hiddenWhileLocked(user),
            )
        }
    }

    private fun hiddenWhileLocked(user: UserHandle): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return try {
            launcherApps.getLauncherUserInfo(user)?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN) == true
        } catch (e: SecurityException) {
            Log.w(TAG, "could not read private space settings", e)
            false
        }
    }

    private companion object {
        const val TAG = "ProfilesRepository"
    }
}

/**
 * fires once at start and whenever a profile appears, goes away, pauses, or unpauses. the managed
 * broadcasts cover work profiles on every version; android 14 and 15 add generic ones for any profile.
 */
internal fun profileSignals(context: Context): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply { profileActions().forEach(::addAction) }
    // below api 33 the flag is ignored, and these broadcasts come only from the system on every version
    @Suppress("InlinedApi")
    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { context.unregisterReceiver(receiver) }
}

internal fun profileActions(): List<String> = buildList {
    add(Intent.ACTION_MANAGED_PROFILE_ADDED)
    add(Intent.ACTION_MANAGED_PROFILE_REMOVED)
    add(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
    add(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        add(Intent.ACTION_PROFILE_ADDED)
        add(Intent.ACTION_PROFILE_REMOVED)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        add(Intent.ACTION_PROFILE_AVAILABLE)
        add(Intent.ACTION_PROFILE_UNAVAILABLE)
    }
}
