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
    val profileKind: ProfileKind = ProfileKind.PERSONAL,
) {
    /** a managed work profile, whose apps get their own drawer tab */
    val isWorkProfile: Boolean get() = profileKind == ProfileKind.WORK

    /** android 15's private space, whose apps stay in its own drawer tab */
    val isPrivateProfile: Boolean get() = profileKind == ProfileKind.PRIVATE

    /**
     * private apps never leave the drawer, so nothing private is left on home, in the dock, or in a
     * picker while the space is locked
     */
    val canLeaveDrawer: Boolean get() = profileKind != ProfileKind.PRIVATE
}

/** which kind of profile an app belongs to, which decides its drawer tab and where it may be placed */
enum class ProfileKind { PERSONAL, WORK, PRIVATE }
