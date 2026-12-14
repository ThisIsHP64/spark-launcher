package dev.gearturner.sparklauncher.core.model

import kotlinx.serialization.Serializable

/**
 * identifies one launchable activity for one user profile.
 * the profile is stored as a serial number because user handles are not stable across reboots.
 */
@Serializable
data class AppKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)

data class AppInfo(
    val key: AppKey,
    val label: String,
    /** true for any profile other than the main user, such as a work profile or a clone profile */
    val isManagedProfile: Boolean,
    val firstInstallTime: Long,
    /** true only for a managed work profile, whose apps get their own drawer tab */
    val isWorkProfile: Boolean = false,
)
