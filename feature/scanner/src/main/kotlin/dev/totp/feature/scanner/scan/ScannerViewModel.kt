package dev.totp.feature.scanner.scan

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.totp.core.database.repository.AccountRepository
import dev.totp.core.model.Outcome
import dev.totp.feature.scanner.messageRes
import dev.totp.feature.scanner.parser.OtpAuthUriParser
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
    @StringRes val errorRes: Int? = null,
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
            is Outcome.Failure -> reject(raw, parsed.error.messageRes())
            is Outcome.Success -> {
                _state.update { it.copy(isSaving = true, errorRes = null) }
                viewModelScope.launch {
                    when (val saved = repository.add(parsed.value)) {
                        is Outcome.Success -> {
                            val account = saved.value
                            effectChannel.send(ScannerEffect.AccountAdded(account.issuer.ifBlank { account.accountName }))
                        }
                        is Outcome.Failure -> {
                            _state.update { it.copy(isSaving = false) }
                            reject(raw, saved.error.messageRes())
                        }
                    }
                }
            }
        }
    }

    private fun reject(raw: String, @StringRes message: Int) {
        lastRejected = raw
        _state.update { it.copy(errorRes = message) }
    }
}
