package dev.gearturner.sparklauncher.core.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dev.gearturner.sparklauncher.core.model.ProfileKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ProfilesRepositoryTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    private fun repository(): ProfilesRepository {
        val context = RuntimeEnvironment.getApplication()
        return ProfilesRepository(
            context,
            context.getSystemService(LauncherApps::class.java),
            context.getSystemService(Context.USER_SERVICE) as UserManager,
            scope,
        )
    }

    @Test
    @Config(sdk = [35])
    fun theMainUserIsPersonal() {
        assertEquals(ProfileKind.PERSONAL, repository().kindOf(Process.myUserHandle()))
    }

    @Test
    @Config(sdk = [34])
    fun beforeAndroid15AnyOtherProfileIsWork() {
        assertEquals(ProfileKind.WORK, repository().kindOf(UserHandle.getUserHandleForUid(10 * 100_000)))
    }

    @Test
    @Config(sdk = [35])
    fun aProfileThatIsGoneCannotBePaused() {
        assertTrue(repository().setPaused(serial = 999, paused = true) is ProfileToggleResult.Failed)
    }

    @Test
    @Config(sdk = [33])
    fun olderVersionsHearOnlyTheManagedProfileBroadcasts() {
        val actions = profileActions()
        assertTrue(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE in actions)
        assertEquals(4, actions.size)
    }

    @Test
    @Config(sdk = [35])
    fun android15HearsEveryProfilePauseAndUnpause() {
        val actions = profileActions()
        assertTrue(Intent.ACTION_PROFILE_AVAILABLE in actions)
        assertTrue(Intent.ACTION_PROFILE_UNAVAILABLE in actions)
        assertTrue(Intent.ACTION_PROFILE_ADDED in actions)
    }

    @Test
    @Config(sdk = [35])
    fun privateSpaceSettingsNeedAndroid16() {
        assertFalse(repository().hasPrivateSpaceSettings)
    }

    @Test
    @Config(sdk = [35])
    fun helpersPickProfilesByKindAndPauseState() {
        val states = listOf(
            ProfileState(serial = 10, kind = ProfileKind.WORK, paused = true),
            ProfileState(serial = 11, kind = ProfileKind.PRIVATE, paused = false),
        )
        assertEquals(10L, states.ofKind(ProfileKind.WORK)?.serial)
        assertNull(states.ofKind(ProfileKind.PERSONAL))
        assertEquals(setOf(10L), states.pausedSerials())
    }
}
