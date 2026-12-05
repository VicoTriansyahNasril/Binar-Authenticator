package dev.binar.feature.authenticator.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.repository.GroupRepository
import dev.binar.core.model.Account
import dev.binar.core.model.AccountGroup
import dev.binar.core.model.AccountLimits
import dev.binar.core.model.Outcome
import dev.binar.core.model.VaultError
import dev.binar.feature.authenticator.navigation.EditAccountRoute
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LabelProblem { BothEmpty, TooLong }

sealed interface EditEffect {
    data object Saved : EditEffect
    data object Failed : EditEffect
}

/** Edits the account's label, group and pin. Its token (secret, algorithm, digits, period) is fixed. */
@HiltViewModel
class EditAccountViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accounts: AccountRepository,
    groupRepository: GroupRepository,
) : ViewModel() {

    val accountId: String = savedStateHandle.toRoute<EditAccountRoute>().accountId

    /** The stored account; null while loading, and after it disappears. */
    var original by mutableStateOf<Account?>(null)
        private set
    var missing by mutableStateOf(false)
        private set

    var issuer by mutableStateOf("")
        private set
    var accountName by mutableStateOf("")
        private set
    var groupId by mutableStateOf<String?>(null)
        private set
    var pinned by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var showErrors by mutableStateOf(false)
        private set

    val groups: StateFlow<List<AccountGroup>> =
        groupRepository.groups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val effectChannel = Channel<EditEffect>(Channel.BUFFERED)
    val effects: Flow<EditEffect> = effectChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            val account = accounts.vault.first().accounts.firstOrNull { it.id == accountId }
            if (account == null) {
                missing = true
            } else {
                original = account
                issuer = account.issuer
                accountName = account.accountName
                groupId = account.groupId
                pinned = account.isPinned
            }
        }
    }

    val issuerProblem: LabelProblem?
        get() = if (issuer.trim().length > AccountLimits.MAX_LABEL_LENGTH) LabelProblem.TooLong else null

    val nameProblem: LabelProblem?
        get() = when {
            issuer.isBlank() && accountName.isBlank() -> LabelProblem.BothEmpty
            accountName.trim().length > AccountLimits.MAX_LABEL_LENGTH -> LabelProblem.TooLong
            else -> null
        }

    fun onIssuerChange(value: String) { issuer = value.take(AccountLimits.MAX_LABEL_LENGTH + 16) }
    fun onAccountNameChange(value: String) { accountName = value.take(AccountLimits.MAX_LABEL_LENGTH + 16) }
    fun onGroupChange(value: String?) { groupId = value }
    fun onPinnedChange(value: Boolean) { pinned = value }

    fun save() {
        val account = original ?: return
        if (saving) return
        showErrors = true
        if (issuerProblem != null || nameProblem != null) return
        saving = true
        viewModelScope.launch {
            val newIssuer = issuer.trim()
            val newName = accountName.trim()
            // A group deleted in the meantime counts as "no group".
            val newGroup = groupId?.takeIf { id -> groups.value.any { it.id == id } }
            val results = buildList {
                if (newIssuer != account.issuer || newName != account.accountName) add(accounts.rename(account.id, newIssuer, newName))
                if (newGroup != account.groupId) add(accounts.setGroup(account.id, newGroup))
                if (pinned != account.isPinned) add(accounts.setPinned(account.id, pinned))
            }
            saving = false
            val failed = results.any { it is Outcome.Failure && it.error != VaultError.NotFound }
            effectChannel.send(if (failed) EditEffect.Failed else EditEffect.Saved)
        }
    }
}
