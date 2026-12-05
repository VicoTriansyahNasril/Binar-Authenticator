package dev.binar.feature.scanner.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.model.Outcome
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.feature.scanner.toErrorText
import dev.binar.feature.scanner.parser.OtpAuthUriParser
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScannerUiState(
    val isSaving: Boolean = false,
    val error: ErrorText? = null,
)

sealed interface ScannerEffect {
    data class AccountAdded(val label: String) : ScannerEffect
}

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val repository: AccountRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val effectChannel = Channel<ScannerEffect>(Channel.BUFFERED)
    val effects: Flow<ScannerEffect> = effectChannel.receiveAsFlow()

    /**
     * The analyzer reports the same code many times per second. A code that was already
     * rejected is ignored until a different one is seen, so the error stays readable
     * instead of flickering, and nothing is saved twice.
     */
    private var lastRejected: String? = null

    fun onQrDetected(raw: String) {
        if (_state.value.isSaving || raw == lastRejected) return
        when (val parsed = OtpAuthUriParser.parse(raw)) {
            is Outcome.Failure -> reject(raw, parsed.error.toErrorText())
            is Outcome.Success -> {
                _state.update { it.copy(isSaving = true, error = null) }
                viewModelScope.launch {
                    when (val saved = repository.add(parsed.value)) {
                        is Outcome.Success -> {
                            val account = saved.value
                            effectChannel.send(ScannerEffect.AccountAdded(account.issuer.ifBlank { account.accountName }))
                        }
                        is Outcome.Failure -> {
                            _state.update { it.copy(isSaving = false) }
                            reject(raw, saved.error.toErrorText())
                        }
                    }
                }
            }
        }
    }

    private fun reject(raw: String, error: ErrorText) {
        lastRejected = raw
        _state.update { it.copy(error = error) }
    }
}
