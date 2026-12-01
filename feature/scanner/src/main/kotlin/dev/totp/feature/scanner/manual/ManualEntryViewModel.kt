package dev.totp.feature.scanner.manual

import androidx.annotation.StringRes
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.totp.core.database.repository.AccountRepository
import dev.totp.core.model.AccountLimits
import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.Outcome
import dev.totp.feature.scanner.messageRes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ManualEntryEffect {
    data class Saved(val label: String) : ManualEntryEffect
}

/**
 * Form state is held as Compose snapshot state (not a StateFlow) so text fields update
 * synchronously — the pattern recommended for TextField state to avoid cursor jumps.
 */
@HiltViewModel
class ManualEntryViewModel @Inject constructor(
    private val repository: AccountRepository,
) : ViewModel() {

    var form by mutableStateOf(ManualEntryForm())
        private set

    /** Errors are shown only after the first submit attempt, then live. */
    var showErrors by mutableStateOf(false)
        private set

    var isSaving by mutableStateOf(false)
        private set

    @get:StringRes
    var saveErrorRes by mutableStateOf<Int?>(null)
        private set

    val errors: FormErrors by derivedStateOf {
        when (val result = ManualEntryValidator.validate(form)) {
            is Outcome.Failure -> result.error
            is Outcome.Success -> FormErrors()
        }
    }

    private val effectChannel = Channel<ManualEntryEffect>(Channel.BUFFERED)
    val effects: Flow<ManualEntryEffect> = effectChannel.receiveAsFlow()

    fun onIssuerChange(value: String) = edit { it.copy(issuer = value.take(INPUT_CAP)) }
    fun onAccountNameChange(value: String) = edit { it.copy(accountName = value.take(INPUT_CAP)) }
    fun onSecretChange(value: String) = edit { it.copy(secret = value.take(SECRET_CAP)) }
    fun onAlgorithmChange(value: OtpAlgorithm) = edit { it.copy(algorithm = value) }
    fun onDigitsChange(value: Int) = edit { it.copy(digits = value) }
    fun onPeriodChange(value: String) = edit { it.copy(period = value.filter(Char::isDigit).take(3)) }

    fun submit() {
        if (isSaving) return
        showErrors = true
        val account = when (val result = ManualEntryValidator.validate(form)) {
            is Outcome.Failure -> return
            is Outcome.Success -> result.value
        }
        isSaving = true
        viewModelScope.launch {
            when (val saved = repository.add(account)) {
                is Outcome.Success -> {
                    form = ManualEntryForm() // drop the secret from memory-held state
                    effectChannel.send(ManualEntryEffect.Saved(saved.value.issuer.ifBlank { saved.value.accountName }))
                }
                is Outcome.Failure -> saveErrorRes = saved.error.messageRes()
            }
            isSaving = false
        }
    }

    private inline fun edit(transform: (ManualEntryForm) -> ManualEntryForm) {
        form = transform(form)
        saveErrorRes = null
    }

    private companion object {
        /** Slightly above the limit so the "too long" message can still be shown. */
        const val INPUT_CAP = AccountLimits.MAX_LABEL_LENGTH + 16
        const val SECRET_CAP = 512
    }
}
