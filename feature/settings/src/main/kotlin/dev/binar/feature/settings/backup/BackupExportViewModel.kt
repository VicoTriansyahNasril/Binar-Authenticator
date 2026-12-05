package dev.binar.feature.settings.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.database.backup.ExportedBackup
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.model.BackupError
import dev.binar.core.model.BackupStamp
import dev.binar.core.model.EpochClock
import dev.binar.core.model.Outcome
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class BackupExportUiState(
    /** Null while the vault is being counted. */
    val accountCount: Int? = null,
    val loadFailed: Boolean = false,
    /** From tapping save until the file is written (or the picker is cancelled). */
    val exporting: Boolean = false,
) {
    val canExport: Boolean get() = !loadFailed && (accountCount ?: 0) > 0
}

sealed interface BackupExportEffect {
    data class PickDestination(val suggestedName: String) : BackupExportEffect
    data object Saved : BackupExportEffect
    data class Problem(val error: ErrorText) : BackupExportEffect
}

@HiltViewModel
class BackupExportViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val accounts: AccountRepository,
    private val backup: BackupRepository,
    private val documents: BackupDocuments,
    private val clock: EpochClock,
) : ViewModel() {

    private val state = MutableStateFlow(BackupExportUiState())
    val uiState: StateFlow<BackupExportUiState> = state.asStateFlow()

    private val effectChannel = Channel<BackupExportEffect>(Channel.BUFFERED)
    val effects: Flow<BackupExportEffect> = effectChannel.receiveAsFlow()

    /** Encryption (PBKDF2 is deliberately slow) starts while the user is picking a file. */
    private var pendingExport: Deferred<Outcome<ExportedBackup, BackupError>>? = null

    init {
        viewModelScope.launch {
            val snapshot = accounts.snapshot()
            state.update { it.copy(accountCount = snapshot.accounts.size, loadFailed = snapshot.loadFailed) }
        }
    }

    /** Takes ownership of [password] and wipes it once the key has been derived. */
    fun startExport(password: CharArray) {
        val current = state.value
        if (current.exporting || !current.canExport || password.size < BackupRepository.MIN_PASSWORD_LENGTH) {
            password.fill('\u0000')
            return
        }
        state.update { it.copy(exporting = true) }
        pendingExport?.cancel()
        pendingExport = viewModelScope.async {
            try {
                backup.export(password)
            } finally {
                password.fill('\u0000')
            }
        }
        val today = Instant.ofEpochMilli(clock.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()
        send(BackupExportEffect.PickDestination(BackupFormat.exportFileName(today)))
    }

    fun onExportDestination(uri: Uri?) {
        val pending = pendingExport
        pendingExport = null
        if (pending == null || uri == null) {
            pending?.cancel()
            state.update { it.copy(exporting = false) }
            return
        }
        viewModelScope.launch {
            val sealed = pending.await()
            val result = when (sealed) {
                is Outcome.Failure -> sealed
                is Outcome.Success -> documents.write(uri, sealed.value.bytes)
            }
            when (result) {
                is Outcome.Success -> {
                    val count = (sealed as Outcome.Success).value.accountCount
                    try {
                        settingsRepository.recordBackup(BackupStamp(clock.currentTimeMillis(), count))
                    } catch (_: IOException) {
                        // The file is safely written; only the "last backup" line goes stale.
                    }
                    send(BackupExportEffect.Saved)
                }
                is Outcome.Failure -> {
                    documents.discard(uri)
                    state.update { it.copy(exporting = false) }
                    send(BackupExportEffect.Problem(result.error.toErrorText()))
                }
            }
        }
    }

    override fun onCleared() {
        pendingExport?.cancel()
    }

    private fun send(effect: BackupExportEffect) {
        viewModelScope.launch { effectChannel.send(effect) }
    }
}
