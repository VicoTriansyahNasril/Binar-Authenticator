package dev.totp.feature.settings.ui

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.totp.core.crypto.auth.DeviceAuthenticators
import dev.totp.core.crypto.auth.LockAvailability
import dev.totp.core.database.backup.BackupRepository
import dev.totp.core.database.repository.AccountRepository
import dev.totp.core.database.settings.SettingsRepository
import dev.totp.core.model.AppSettings
import dev.totp.core.model.BackupError
import dev.totp.core.model.ClipboardTimeout
import dev.totp.core.model.ImportSummary
import dev.totp.core.model.LockTimeout
import dev.totp.core.model.Outcome
import dev.totp.core.model.VaultError
import dev.totp.feature.settings.R
import dev.totp.feature.settings.backup.BackupDocuments
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class BackupActivity { Idle, Exporting, Importing }

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val lockAvailability: LockAvailability = LockAvailability.Available,
    val backupActivity: BackupActivity = BackupActivity.Idle,
)

sealed interface SettingsEffect {
    data class PickExportDestination(val suggestedName: String) : SettingsEffect
    data class Message(@StringRes val res: Int) : SettingsEffect
    data class ImportFinished(val summary: ImportSummary) : SettingsEffect
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val accounts: AccountRepository,
    private val backup: BackupRepository,
    private val documents: BackupDocuments,
) : ViewModel() {

    private val lockAvailability = MutableStateFlow(DeviceAuthenticators.availability(context))
    private val backupActivity = MutableStateFlow(BackupActivity.Idle)

    val uiState: StateFlow<SettingsUiState> =
        combine(settingsRepository.settings, lockAvailability, backupActivity, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    /** Encryption (PBKDF2 is deliberately slow) starts while the user is picking a file. */
    private var pendingExport: Deferred<Outcome<ByteArray, BackupError>>? = null

    /** Re-check on resume: the user may have just set up a screen lock in system settings. */
    fun refreshLockAvailability() {
        lockAvailability.value = DeviceAuthenticators.availability(context)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        refreshLockAvailability()
        if (enabled && lockAvailability.value != LockAvailability.Available) {
            send(SettingsEffect.Message(R.string.settings_lock_unavailable))
            return
        }
        viewModelScope.launch { settingsRepository.setAppLockEnabled(enabled) }
    }

    fun setLockTimeout(timeout: LockTimeout) {
        viewModelScope.launch { settingsRepository.setLockTimeout(timeout) }
    }

    fun setClipboardTimeout(timeout: ClipboardTimeout) {
        viewModelScope.launch { settingsRepository.setClipboardTimeout(timeout) }
    }

    /** Takes ownership of [password] and wipes it once the key has been derived. */
    fun startExport(password: CharArray) {
        if (backupActivity.value != BackupActivity.Idle) {
            password.fill('\u0000')
            return
        }
        viewModelScope.launch {
            if (accounts.snapshot().accounts.isEmpty()) {
                password.fill('\u0000')
                send(SettingsEffect.Message(R.string.backup_error_empty))
                return@launch
            }
            pendingExport?.cancel()
            pendingExport = viewModelScope.async {
                try {
                    backup.export(password)
                } finally {
                    password.fill('\u0000')
                }
            }
            send(SettingsEffect.PickExportDestination("totp-backup-${LocalDate.now()}.totpbak"))
        }
    }

    fun onExportDestination(uri: Uri?) {
        val pending = pendingExport ?: return
        pendingExport = null
        if (uri == null) {
            pending.cancel()
            return
        }
        backupActivity.value = BackupActivity.Exporting
        viewModelScope.launch {
            val result = when (val sealed = pending.await()) {
                is Outcome.Failure -> sealed
                is Outcome.Success -> documents.write(uri, sealed.value)
            }
            backupActivity.value = BackupActivity.Idle
            when (result) {
                is Outcome.Success -> send(SettingsEffect.Message(R.string.backup_export_done))
                is Outcome.Failure -> {
                    documents.discard(uri)
                    send(SettingsEffect.Message(result.error.messageRes()))
                }
            }
        }
    }

    /** Takes ownership of [password] and wipes it when done. */
    fun import(uri: Uri, password: CharArray) {
        if (backupActivity.value != BackupActivity.Idle) {
            password.fill('\u0000')
            return
        }
        backupActivity.value = BackupActivity.Importing
        viewModelScope.launch {
            val result = try {
                when (val read = documents.read(uri)) {
                    is Outcome.Failure -> read
                    is Outcome.Success -> backup.import(read.value, password)
                }
            } finally {
                password.fill('\u0000')
            }
            backupActivity.value = BackupActivity.Idle
            when (result) {
                is Outcome.Success -> send(SettingsEffect.ImportFinished(result.value))
                is Outcome.Failure -> send(SettingsEffect.Message(result.error.messageRes()))
            }
        }
    }

    override fun onCleared() {
        pendingExport?.cancel()
    }

    private fun send(effect: SettingsEffect) {
        viewModelScope.launch { effectChannel.send(effect) }
    }

    private fun BackupError.messageRes(): Int = when (this) {
        BackupError.NotABackupFile -> R.string.backup_error_not_backup
        is BackupError.UnsupportedVersion -> R.string.backup_error_version
        BackupError.WrongPasswordOrCorrupted -> R.string.backup_error_password
        BackupError.InvalidContent -> R.string.backup_error_content
        BackupError.FileTooLarge -> R.string.backup_error_too_large
        BackupError.EmptyVault -> R.string.backup_error_empty
        is BackupError.Io -> R.string.backup_error_io
        is BackupError.Vault -> when (error) {
            VaultError.KeystoreUnavailable, VaultError.KeyInvalidated, VaultError.EncryptionFailed ->
                R.string.backup_error_keystore
            else -> R.string.backup_error_io
        }
    }
}
