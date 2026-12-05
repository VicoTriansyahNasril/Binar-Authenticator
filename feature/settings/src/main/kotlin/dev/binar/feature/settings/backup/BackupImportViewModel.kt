package dev.binar.feature.settings.backup

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.model.BackupError
import dev.binar.core.model.DuplicatePolicy
import dev.binar.core.model.ImportSummary
import dev.binar.core.model.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PickedBackup(val uri: Uri, val name: String? = null, val sizeBytes: Long? = null)

data class BackupImportUiState(
    val file: PickedBackup? = null,
    val duplicates: DuplicatePolicy = DuplicatePolicy.Skip,
    val importing: Boolean = false,
    val error: BackupError? = null,
    val result: ImportSummary? = null,
) {
    /** Wrong password is shown under the field; everything else as a callout. */
    val passwordRejected: Boolean get() = error == BackupError.WrongPasswordOrCorrupted
}

@HiltViewModel
class BackupImportViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val backup: BackupRepository,
    private val documents: BackupDocuments,
) : ViewModel() {

    private val state = MutableStateFlow(BackupImportUiState())
    val uiState: StateFlow<BackupImportUiState> = state.asStateFlow()

    /** The picker opens by itself once, on first entry. */
    val shouldAutoPick: Boolean get() = savedStateHandle.get<Boolean>(KEY_AUTO_PICKED) != true

    init {
        savedStateHandle.get<Uri>(KEY_URI)?.let(::select)
    }

    fun onAutoPickLaunched() {
        savedStateHandle[KEY_AUTO_PICKED] = true
    }

    fun onFilePicked(uri: Uri?) {
        if (uri == null || state.value.importing) return
        savedStateHandle[KEY_URI] = uri
        select(uri)
    }

    fun setDuplicatePolicy(policy: DuplicatePolicy) {
        state.update { if (it.result == null) it.copy(duplicates = policy) else it }
    }

    /** Editing the password dismisses a stale "wrong password" message. */
    fun onPasswordEdited() {
        if (state.value.passwordRejected) state.update { it.copy(error = null) }
    }

    /** Takes ownership of [password] and wipes it when done. */
    fun import(password: CharArray) {
        val current = state.value
        val file = current.file
        if (file == null || current.importing || current.result != null || password.isEmpty()) {
            password.fill('\u0000')
            return
        }
        state.update { it.copy(importing = true, error = null) }
        viewModelScope.launch {
            val outcome = try {
                when (val read = documents.read(file.uri)) {
                    is Outcome.Failure -> read
                    is Outcome.Success -> backup.import(read.value, password, current.duplicates)
                }
            } finally {
                password.fill('\u0000')
            }
            state.update {
                when (outcome) {
                    is Outcome.Success -> it.copy(importing = false, result = outcome.value)
                    is Outcome.Failure -> it.copy(importing = false, error = outcome.error)
                }
            }
        }
    }

    private fun select(uri: Uri) {
        state.update { it.copy(file = PickedBackup(uri), error = null, result = null) }
        viewModelScope.launch {
            val info = documents.describe(uri)
            state.update {
                if (it.file?.uri == uri) it.copy(file = PickedBackup(uri, info.name, info.sizeBytes)) else it
            }
        }
    }

    private companion object {
        const val KEY_URI = "backup_uri"
        const val KEY_AUTO_PICKED = "auto_picked"
    }
}
