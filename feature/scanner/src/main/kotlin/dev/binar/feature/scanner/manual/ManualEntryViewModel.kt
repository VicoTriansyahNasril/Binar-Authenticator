package dev.binar.feature.scanner.manual

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.model.AccountLimits
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.Outcome
import dev.binar.feature.scanner.toErrorText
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
 * Validation runs live; [visibleErrors] decides which problems are worth showing yet.
 */
@HiltViewModel
class ManualEntryViewModel @Inject constructor(
    private val repository: AccountRepository,
) : ViewModel() {

    var form by mutableStateOf(ManualEntryForm())
        private set

    var isSaving by mutableStateOf(false)
        private set

    var saveError by mutableStateOf<ErrorText?>(null)
        private set

    /** Set by a save attempt: from then on every error is shown. */
    private var submitted by mutableStateOf(false)

    /** Fields that had focus at some point / fields that were left after having focus. */
    private var focused by mutableStateOf(emptySet<ManualField>())
    private var touched by mutableStateOf(emptySet<ManualField>())

    private val validation by derivedStateOf { ManualEntryValidator.validate(form) }

    /** The account the form describes, or null while it is incomplete. Drives the live preview. */
    val validAccount: NewAccount? by derivedStateOf { (validation as? Outcome.Success)?.value }

    val visibleErrors: FormErrors by derivedStateOf {
        when (val result = validation) {
            is Outcome.Failure -> result.error.visible(form, touched, submitted)
            is Outcome.Success -> FormErrors()
        }
    }

    val canSave: Boolean get() = validAccount != null && !isSaving

    private val effectChannel = Channel<ManualEntryEffect>(Channel.BUFFERED)
    val effects: Flow<ManualEntryEffect> = effectChannel.receiveAsFlow()

    fun onIssuerChange(value: String) = edit { it.copy(issuer = value.take(INPUT_CAP)) }
    fun onAccountNameChange(value: String) = edit { it.copy(accountName = value.take(INPUT_CAP)) }
    fun onSecretChange(value: String) = edit { it.copy(secret = value.take(SECRET_CAP)) }
    fun onAlgorithmChange(value: OtpAlgorithm) = edit { it.copy(algorithm = value) }
    fun onDigitsChange(value: Int) = edit { it.copy(digits = value) }
    fun onPeriodChange(value: String) = edit { it.copy(period = value.filter(Char::isDigit).take(3)) }

    fun onFocusChange(field: ManualField, hasFocus: Boolean) {
        if (hasFocus) {
            focused = focused + field
        } else if (field in focused && field !in touched) {
            touched = touched + field
        }
    }

    fun submit() {
        if (isSaving) return
        submitted = true
        val account = validAccount ?: return
        isSaving = true
        viewModelScope.launch {
            when (val saved = repository.add(account)) {
                is Outcome.Success -> {
                    form = ManualEntryForm() // drop the secret from memory-held state
                    submitted = false
                    focused = emptySet()
                    touched = emptySet()
                    effectChannel.send(ManualEntryEffect.Saved(saved.value.issuer.ifBlank { saved.value.accountName }))
                }
                is Outcome.Failure -> saveError = saved.error.toErrorText()
            }
            isSaving = false
        }
    }

    private inline fun edit(transform: (ManualEntryForm) -> ManualEntryForm) {
        form = transform(form)
        saveError = null
    }

    private companion object {
        /** Slightly above the limit so the "too long" message can still be shown. */
        const val INPUT_CAP = AccountLimits.MAX_LABEL_LENGTH + 16
        const val SECRET_CAP = 512
    }
}
