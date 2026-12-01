package dev.totp.feature.authenticator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.totp.core.crypto.Totp
import dev.totp.core.database.repository.AccountRepository
import dev.totp.core.database.settings.SettingsRepository
import dev.totp.core.model.Account
import dev.totp.core.model.Outcome
import dev.totp.core.model.VaultError
import dev.totp.core.model.VaultSnapshot
import dev.totp.feature.authenticator.clipboard.SecureClipboard
import dev.totp.core.model.EpochClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val repository: AccountRepository,
    private val settings: SettingsRepository,
    private val clipboard: SecureClipboard,
    private val clock: EpochClock,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val listBuilder = AccountListBuilder()

    /** Latest decrypted accounts, used to compute a *fresh* code at copy time. */
    @Volatile
    private var latestAccounts: List<Account> = emptyList()
    private var lastDeleted: Account? = null

    private val effectChannel = Channel<AccountsEffect>(Channel.BUFFERED)
    val effects: Flow<AccountsEffect> = effectChannel.receiveAsFlow()

    /**
     * Emits right after every wall-clock second boundary. Codes only change at step
     * boundaries, and `distinctUntilChanged` + StateFlow equality mean the UI sees a new
     * state only when a code (or the data) really changed — not every second.
     */
    private val secondTicks: Flow<Long> = flow {
        while (true) {
            val now = clock.currentTimeMillis()
            emit(now)
            delay(1_000L - Math.floorMod(now, 1_000L))
        }
    }

    val uiState: StateFlow<AccountsUiState> =
        combine(repository.vault.onEach { latestAccounts = it.accounts }, query, secondTicks, ::toUiState)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AccountsUiState.Loading)

    fun onIntent(intent: AccountsIntent) {
        when (intent) {
            is AccountsIntent.QueryChanged -> query.value = intent.query
            is AccountsIntent.Copy -> copy(intent.id)
            is AccountsIntent.TogglePin -> togglePin(intent.id)
            is AccountsIntent.Delete -> delete(intent.id)
            AccountsIntent.UndoDelete -> undoDelete()
            AccountsIntent.PurgeUnreadable -> purgeUnreadable()
        }
    }

    private fun toUiState(snapshot: VaultSnapshot, query: String, now: Long): AccountsUiState =
        AccountsUiState.Ready(
            query = query,
            items = listBuilder.build(snapshot.accounts, query, now),
            totalCount = snapshot.accounts.size,
            unreadableCount = snapshot.unreadableCount,
            loadFailed = snapshot.loadFailed,
        )

    private fun copy(id: String) {
        val account = latestAccounts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val timeout = settings.settings.first().clipboardTimeout
            val code = Totp.generate(account.secret, account.parameters, clock.currentTimeMillis()).code
            when (val result = clipboard.copy(code, timeout.millis)) {
                is SecureClipboard.CopyResult.Copied -> effectChannel.send(
                    AccountsEffect.Copied((timeout.millis / 1000).toInt(), showMessage = !result.systemConfirms),
                )
                SecureClipboard.CopyResult.Failed -> effectChannel.send(AccountsEffect.Failed(FailureReason.Clipboard))
            }
        }
    }

    private fun togglePin(id: String) {
        val account = latestAccounts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { repository.setPinned(id, !account.isPinned).reportFailure() }
    }

    private fun delete(id: String) {
        val account = latestAccounts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            when (val result = repository.delete(id)) {
                is Outcome.Success -> {
                    lastDeleted = account
                    effectChannel.send(AccountsEffect.Deleted(account.issuer.ifBlank { account.accountName }))
                }
                is Outcome.Failure -> result.reportFailure()
            }
        }
    }

    private fun undoDelete() {
        val account = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch { repository.restore(account).reportFailure() }
    }

    private fun purgeUnreadable() {
        viewModelScope.launch {
            when (val result = repository.purgeUnreadable()) {
                is Outcome.Success -> effectChannel.send(AccountsEffect.Purged)
                is Outcome.Failure -> result.reportFailure()
            }
        }
    }

    private suspend fun Outcome<*, VaultError>.reportFailure() {
        if (this !is Outcome.Failure) return
        val reason = when (error) {
            VaultError.KeystoreUnavailable, VaultError.KeyInvalidated, VaultError.EncryptionFailed -> FailureReason.Keystore
            is VaultError.StorageFailure -> FailureReason.Storage
            // The row vanished concurrently: the list already reflects reality.
            VaultError.NotFound -> return
            VaultError.DuplicateAccount -> FailureReason.Generic
        }
        effectChannel.send(AccountsEffect.Failed(reason))
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
