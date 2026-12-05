package dev.binar.feature.authenticator.groups

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.repository.GroupError
import dev.binar.core.database.repository.GroupRepository
import dev.binar.core.model.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class GroupRow(val id: String, val name: String, val count: Int)

@HiltViewModel
class GroupsViewModel @Inject constructor(
    private val groups: GroupRepository,
    accounts: AccountRepository,
) : ViewModel() {

    val rows: StateFlow<List<GroupRow>?> = combine(groups.groups, accounts.vault) { list, vault ->
        list.map { group -> GroupRow(group.id, group.name, vault.accounts.count { it.groupId == group.id }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _error = MutableStateFlow<GroupError?>(null)
    val error: StateFlow<GroupError?> = _error.asStateFlow()

    /** Returns true when the group was created (so the field can be cleared). */
    fun add(name: String, onDone: (Boolean) -> Unit) {
        if (name.isBlank()) return
        viewModelScope.launch {
            when (val result = groups.create(name)) {
                is Outcome.Success -> {
                    _error.value = null
                    onDone(true)
                }
                is Outcome.Failure -> {
                    _error.value = result.error
                    onDone(false)
                }
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun remove(id: String) {
        viewModelScope.launch { (groups.delete(id) as? Outcome.Failure)?.let { _error.value = it.error } }
    }

    fun reorder(ids: List<String>) {
        viewModelScope.launch { (groups.reorder(ids) as? Outcome.Failure)?.let { _error.value = it.error } }
    }
}
