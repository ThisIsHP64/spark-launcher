package dev.gearturner.sparklauncher.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.gearturner.sparklauncher.core.apps.NotificationDots
import dev.gearturner.sparklauncher.core.apps.SparkAccessibility
import dev.gearturner.sparklauncher.core.model.LauncherSettings
import javax.inject.Inject

/** something optional the user can let spark do, each on its own page */
internal enum class Access { NOTIFICATIONS, CONTACTS, ACCESSIBILITY }

/** why the last try at a page did not end with access */
internal enum class AccessHint { REFUSED, NO_PAGE }

/** what an access page shows. access can be granted while its feature is switched off, so the two are kept apart */
internal data class AccessState(val granted: Boolean, val on: Boolean, val hint: AccessHint?)

internal fun accessState(
    access: Access,
    settings: LauncherSettings,
    granted: Set<Access>,
    refused: Collection<Access>,
    noPage: Set<Access>,
): AccessState {
    val allowed = access in granted
    val wanted = when (access) {
        Access.NOTIFICATIONS -> settings.notificationDots
        Access.CONTACTS -> settings.searchContacts
        Access.ACCESSIBILITY -> true
    }
    val hint = when {
        allowed -> null
        access in noPage -> AccessHint.NO_PAGE
        access in refused -> AccessHint.REFUSED
        else -> null
    }
    return AccessState(granted = allowed, on = allowed && wanted, hint = hint)
}

/** the feature behind [access] switched on; the accessibility service has no switch, since gestures decide its use */
internal fun LauncherSettings.withFeature(access: Access): LauncherSettings = when (access) {
    Access.NOTIFICATIONS -> copy(notificationDots = true)
    Access.CONTACTS -> copy(searchContacts = true)
    Access.ACCESSIBILITY -> this
}

/** what android has granted and where the rest is granted, behind an interface so the flow is tested without android */
internal interface SystemAccess {
    fun granted(): Set<Access>

    /** the system page that grants [access], or null when android asks with a prompt instead */
    fun settingsPage(access: Access): Intent?

    fun appInfo(): Intent
}

internal class AndroidSystemAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dots: NotificationDots,
) : SystemAccess {

    override fun granted(): Set<Access> = Access.entries.filterTo(mutableSetOf()) { access ->
        when (access) {
            Access.NOTIFICATIONS -> dots.isAccessGranted()
            Access.CONTACTS -> context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            Access.ACCESSIBILITY -> SparkAccessibility.isEnabled(context)
        }
    }

    override fun settingsPage(access: Access): Intent? = when (access) {
        Access.NOTIFICATIONS -> dots.settingsIntent()
        Access.CONTACTS -> null
        Access.ACCESSIBILITY -> SparkAccessibility.settingsIntent()
    }

    override fun appInfo(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

@Module
@InstallIn(SingletonComponent::class)
internal interface SystemAccessModule {
    @Binds
    fun systemAccess(android: AndroidSystemAccess): SystemAccess
}
