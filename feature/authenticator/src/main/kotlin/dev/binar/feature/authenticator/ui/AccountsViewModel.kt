package dev.binar.feature.authenticator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.crypto.Totp
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.repository.GroupRepository
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.model.Account
import dev.binar.core.model.AccountGroup
import dev.binar.core.model.AppSettings
import dev.binar.core.model.EpochClock
import dev.binar.core.model.Outcome
import dev.binar.core.model.VaultError
import dev.binar.core.model.VaultSnapshot
import dev.binar.feature.authenticator.clipboard.SecureClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val repository: AccountRepository,
    private val groups: GroupRepository,
    private val settings: SettingsRepository,
    private val clipboard: SecureClipboard,
    private val clock: EpochClock,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedGroup = MutableStateFlow<String?>(null)
    private val retry = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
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

    /** "Coba lagi" re-decrypts every row, so rows that failed on a flaky Keystore get another chance. */
    private val vault: Flow<VaultSnapshot> = merge(repository.vault, retry.map { repository.snapshot() })
        .onEach { latestAccounts = it.accounts }

    private val filters = combine(query, selectedGroup) { q, g -> q to g }

    val uiState: StateFlow<AccountsUiState> =
        combine(vault, groups.groups, settings.settings, filters, secondTicks) { snapshot, groupList, prefs, filter, now ->
            toUiState(snapshot, groupList, prefs, filter.first, filter.second, now)
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AccountsUiState.Loading)

    fun onIntent(intent: AccountsIntent) {
        when (intent) {
            is AccountsIntent.QueryChanged -> query.value = intent.query
            is AccountsIntent.SelectGroup -> selectedGroup.value = intent.groupId
            is AccountsIntent.Copy -> copy(intent.id)
            is AccountsIntent.TogglePin -> togglePin(intent.id)
            is AccountsIntent.Delete -> delete(intent.id)
            AccountsIntent.UndoDelete -> undoDelete()
            AccountsIntent.PurgeUnreadable -> purgeUnreadable()
            AccountsIntent.Retry -> retry.tryEmit(Unit)
            is AccountsIntent.Reorder -> reorder(intent.orderedIds)
            is AccountsIntent.SetSortOrder -> persist { setSortOrder(intent.order) }
            is AccountsIntent.SetGroupSections -> persist { setGroupSections(intent.enabled) }
            is AccountsIntent.SetPinnedOnTop -> persist { setPinnedOnTop(intent.enabled) }
        }
    }

    private fun toUiState(
        snapshot: VaultSnapshot,
        groupList: List<AccountGroup>,
        prefs: AppSettings,
        query: String,
        groupId: String?,
        now: Long,
    ): AccountsUiState {
        val options = ListOptions(query, groupId, prefs.sortOrder, prefs.groupSections, prefs.pinnedOnTop)
        val built = listBuilder.build(snapshot.accounts, groupList, options, now)
        return AccountsUiState.Ready(
            query = query,
            sections = built.sections,
            chips = built.chips,
            selectedGroupId = built.selectedGroupId,
            totalCount = snapshot.accounts.size,
            unreadableCount = snapshot.unreadableCount,
            loadFailed = snapshot.loadFailed,
            sortOrder = prefs.sortOrder,
            groupSections = prefs.groupSections,
            pinnedOnTop = prefs.pinnedOnTop,
            hideCodes = prefs.hideCodes,
            appLockEnabled = prefs.appLockEnabled,
        )
    }

    private fun copy(id: String) {
        val account = latestAccounts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val timeout = settings.settings.first().clipboardTimeout
            val code = Totp.generate(account.secret, account.parameters, clock.currentTimeMillis()).code
            when (clipboard.copy(code, timeout.millis)) {
                is SecureClipboard.CopyResult.Copied -> {
                    effectChannel.send(AccountsEffect.Copied(account.issuer.ifBlank { account.accountName }, (timeout.millis / 1000).toInt()))
                    repository.recordCopy(id)
                }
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

    private fun reorder(orderedIds: List<String>) {
        if (orderedIds.size < 2) return
        val fullOrder = latestAccounts.sortedWith(AccountListBuilder.MANUAL).map { it.id }
        viewModelScope.launch {
            repository.reorder(AccountListBuilder.applyReorder(fullOrder, orderedIds)).reportFailure()
        }
    }

    private fun purgeUnreadable() {
        viewModelScope.launch {
            when (val result = repository.purgeUnreadable()) {
                is Outcome.Success -> effectChannel.send(AccountsEffect.Purged)
                is Outcome.Failure -> result.reportFailure()
            }
        }
    }

    private fun persist(write: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            try {
                settings.write()
            } catch (_: IOException) {
                effectChannel.send(AccountsEffect.Failed(FailureReason.Storage))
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
