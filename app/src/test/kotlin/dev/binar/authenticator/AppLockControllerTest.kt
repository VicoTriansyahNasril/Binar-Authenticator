package dev.binar.authenticator

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import dev.binar.authenticator.lock.AppLockController
import dev.binar.authenticator.lock.LockState
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.model.AppSettings
import dev.binar.core.model.BackupStamp
import dev.binar.core.model.ClipboardTimeout
import dev.binar.core.model.LockTimeout
import dev.binar.core.model.SortOrder
import dev.binar.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockControllerTest {

    private class FakeSettings(initial: AppSettings) : SettingsRepository {
        val flow = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = flow
        override suspend fun setAppLockEnabled(enabled: Boolean) = flow.emit(flow.value.copy(appLockEnabled = enabled))
        override suspend fun setLockTimeout(timeout: LockTimeout) = flow.emit(flow.value.copy(lockTimeout = timeout))
        override suspend fun setClipboardTimeout(timeout: ClipboardTimeout) =
            flow.emit(flow.value.copy(clipboardTimeout = timeout))
        override suspend fun setThemeMode(mode: ThemeMode) = flow.emit(flow.value.copy(themeMode = mode))
        override suspend fun setBlockScreenshots(enabled: Boolean) = flow.emit(flow.value.copy(blockScreenshots = enabled))
        override suspend fun setHideCodes(enabled: Boolean) = flow.emit(flow.value.copy(hideCodes = enabled))
        override suspend fun setSortOrder(order: SortOrder) = flow.emit(flow.value.copy(sortOrder = order))
        override suspend fun setGroupSections(enabled: Boolean) = flow.emit(flow.value.copy(groupSections = enabled))
        override suspend fun setPinnedOnTop(enabled: Boolean) = flow.emit(flow.value.copy(pinnedOnTop = enabled))
        override suspend fun completeOnboarding(appLockEnabled: Boolean) =
            flow.emit(flow.value.copy(appLockEnabled = appLockEnabled, onboardingDone = true))
        override suspend fun recordBackup(stamp: BackupStamp) = flow.emit(flow.value.copy(lastBackup = stamp))
    }

    private val owner = object : LifecycleOwner {
        override val lifecycle: Lifecycle get() = throw UnsupportedOperationException()
    }

    private var clock = 0L
    private val enabled30s = AppSettings(appLockEnabled = true, lockTimeout = LockTimeout.SECONDS_30)

    private fun controller(settings: AppSettings) =
        AppLockController(FakeSettings(settings), TestScope()).apply {
            elapsedRealtime = { clock }
            onSettings(settings)
        }

    @Test
    fun coldStart_withLockEnabled_isLocked_andAutoPromptsOnce() {
        val c = controller(enabled30s)
        assertEquals(LockState.Locked, c.state.value)
        assertTrue(c.consumeAutoPrompt())
        assertFalse(c.consumeAutoPrompt())
    }

    @Test
    fun coldStart_withLockDisabled_isUnlocked() {
        assertEquals(LockState.Unlocked, controller(AppSettings(appLockEnabled = false)).state.value)
    }

    @Test
    fun shortTripToBackground_staysUnlocked() {
        val c = controller(enabled30s).apply { unlock() }
        c.onStop(owner)
        clock += 29_999
        c.onStart(owner)
        assertEquals(LockState.Unlocked, c.state.value)
    }

    @Test
    fun backgroundBeyondTimeout_locks() {
        val c = controller(enabled30s).apply { unlock() }
        c.onStop(owner)
        clock += 30_000
        c.onStart(owner)
        assertEquals(LockState.Locked, c.state.value)
    }

    @Test
    fun immediateTimeout_locksOnAnyReturn_butNotAfterUnlockTrip() {
        val c = controller(AppSettings(appLockEnabled = true, lockTimeout = LockTimeout.IMMEDIATELY))
        // Credential screen in another activity: stop → unlock succeeds → start.
        c.onStop(owner)
        c.unlock()
        c.onStart(owner)
        assertEquals(LockState.Unlocked, c.state.value)

        c.onStop(owner)
        c.onStart(owner)
        assertEquals(LockState.Locked, c.state.value)
    }

    @Test
    fun enablingLockWhileInUse_doesNotLockImmediately_disablingUnlocks() {
        val c = controller(AppSettings(appLockEnabled = false))
        c.onSettings(enabled30s)
        assertEquals(LockState.Unlocked, c.state.value)

        c.onStop(owner)
        clock += 60_000
        c.onStart(owner)
        assertEquals(LockState.Locked, c.state.value)

        c.onSettings(enabled30s.copy(appLockEnabled = false))
        assertEquals(LockState.Unlocked, c.state.value)
    }
}
