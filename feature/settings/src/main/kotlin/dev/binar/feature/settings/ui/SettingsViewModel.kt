package dev.binar.feature.settings.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.binar.core.crypto.auth.DeviceAuthenticators
import dev.binar.core.crypto.auth.LockAvailability
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.model.AppSettings
import dev.binar.core.model.ClipboardTimeout
import dev.binar.core.model.LockTimeout
import dev.binar.core.model.ThemeMode
import dev.binar.feature.settings.R
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val lockAvailability: LockAvailability = LockAvailability.Available,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val lockAvailability = MutableStateFlow(DeviceAuthenticators.availability(context))

    val uiState: StateFlow<SettingsUiState> =
        combine(settingsRepository.settings, lockAvailability, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val problemChannel = Channel<ErrorText>(Channel.BUFFERED)

    /** Failures the user must acknowledge. */
    val problems: Flow<ErrorText> = problemChannel.receiveAsFlow()

    /** Re-check on resume: the user may have just set up a screen lock in system settings. */
    fun refreshLockAvailability() {
        lockAvailability.value = DeviceAuthenticators.availability(context)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        refreshLockAvailability()
        if (enabled && lockAvailability.value != LockAvailability.Available) {
            report(ErrorText(R.string.err_lock_unavailable_title, R.string.err_lock_unavailable_body))
            return
        }
        persist { setAppLockEnabled(enabled) }
    }

    fun setBlockScreenshots(enabled: Boolean) = persist { setBlockScreenshots(enabled) }
    fun setHideCodes(enabled: Boolean) = persist { setHideCodes(enabled) }
    fun setLockTimeout(timeout: LockTimeout) = persist { setLockTimeout(timeout) }
    fun setClipboardTimeout(timeout: ClipboardTimeout) = persist { setClipboardTimeout(timeout) }
    fun setThemeMode(mode: ThemeMode) = persist { setThemeMode(mode) }

    /** Preference writes can fail on a full or broken disk; report instead of crashing. */
    private fun persist(write: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            try {
                settingsRepository.write()
            } catch (_: IOException) {
                report(ErrorText(R.string.err_settings_write_title, R.string.err_settings_write_body))
            }
        }
    }

    private fun report(error: ErrorText) {
        viewModelScope.launch { problemChannel.send(error) }
    }
}
