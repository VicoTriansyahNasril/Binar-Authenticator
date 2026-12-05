package dev.binar.authenticator.lock

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dev.binar.core.database.di.ApplicationScope
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.model.AppSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class LockState {
    /** Settings not read yet: show nothing (never flash codes before we know). */
    Pending,
    Locked,
    Unlocked,
}

/**
 * Process-wide app lock. Locks on cold start and after the app has been in the
 * background for at least the configured timeout. All state changes happen on the
 * main thread (lifecycle callbacks + settings collected on Main).
 */
@Singleton
class AppLockController @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : DefaultLifecycleObserver {

    /** Monotonic clock: immune to the user changing the wall-clock time. */
    internal var elapsedRealtime: () -> Long = SystemClock::elapsedRealtime

    private val _state = MutableStateFlow(LockState.Pending)
    val state: StateFlow<LockState> = _state.asStateFlow()

    private var settings: AppSettings? = null
    private var backgroundedAt: Long? = null
    private var autoPromptAvailable = false

    fun start(
        lifecycle: Lifecycle = ProcessLifecycleOwner.get().lifecycle,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) {
        lifecycle.addObserver(this)
        scope.launch(dispatcher) { settingsRepository.settings.collect(::onSettings) }
    }

    internal fun onSettings(new: AppSettings) {
        val isFirst = settings == null
        settings = new
        when {
            !new.appLockEnabled -> _state.value = LockState.Unlocked
            isFirst -> lock()
            // Enabling the lock while using the app does not lock immediately.
            _state.value == LockState.Pending -> _state.value = LockState.Unlocked
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        val current = settings ?: return
        if (current.appLockEnabled &&
            _state.value == LockState.Unlocked &&
            elapsedRealtime() - since >= current.lockTimeout.millis
        ) {
            lock()
        }
    }

    fun unlock() {
        // Some devices show the credential screen as a separate activity, which sends us
        // through onStop/onStart; don't count that trip as "time in background".
        backgroundedAt = null
        if (_state.value == LockState.Locked) _state.value = LockState.Unlocked
    }

    /** The device no longer has any screen lock: the app lock cannot work, so turn it off. */
    fun disableLock() {
        backgroundedAt = null
        _state.value = LockState.Unlocked
        scope.launch { settingsRepository.setAppLockEnabled(false) }
    }

    /** "Kunci sekarang" from the header: lock right away if the app lock is on. */
    fun lockNow() {
        if (settings?.appLockEnabled == true && _state.value == LockState.Unlocked) lock()
    }

    /** True once per lock event, so the prompt is shown automatically only once. */
    fun consumeAutoPrompt(): Boolean {
        val available = autoPromptAvailable
        autoPromptAvailable = false
        return available
    }

    private fun lock() {
        autoPromptAvailable = true
        _state.value = LockState.Locked
    }
}
