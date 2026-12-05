package dev.binar.feature.authenticator.ui

import androidx.compose.runtime.Immutable
import dev.binar.core.model.SortOrder

@Immutable
data class AccountItem(
    val id: String,
    val issuer: String,
    val accountName: String,
    val code: String,
    val periodSeconds: Int,
    val isPinned: Boolean,
)

/** What a section header says; resolved to text in the UI. */
sealed interface SectionTitle {
    data object Pinned : SectionTitle
    data object All : SectionTitle
    data object Ungrouped : SectionTitle
    data class Group(val name: String) : SectionTitle
}

@Immutable
data class AccountSection(
    /** Stable key for the lazy list; also tells reorders apart from section to section. */
    val key: String,
    val title: SectionTitle,
    val items: List<AccountItem>,
    /** Count shown in the header ("SEMUA AKUN · 5"); null hides it (pinned). */
    val showCount: Boolean,
)

@Immutable
data class GroupChip(val id: String?, val name: String?, val count: Int)

sealed interface AccountsUiState {
    data object Loading : AccountsUiState

    @Immutable
    data class Ready(
        val query: String,
        val sections: List<AccountSection>,
        val chips: List<GroupChip>,
        /** null = "Semua". */
        val selectedGroupId: String?,
        val totalCount: Int,
        val unreadableCount: Int,
        val loadFailed: Boolean,
        val sortOrder: SortOrder,
        val groupSections: Boolean,
        val pinnedOnTop: Boolean,
        val hideCodes: Boolean,
        val appLockEnabled: Boolean,
    ) : AccountsUiState {
        val isEmptyResult: Boolean get() = sections.all { it.items.isEmpty() }

        /** Drag-to-reorder only makes sense when the list shows the manual order, unfiltered by text. */
        val canReorder: Boolean get() = sortOrder == SortOrder.MANUAL && query.isBlank()
    }
}

sealed interface AccountsIntent {
    data class QueryChanged(val query: String) : AccountsIntent
    data class SelectGroup(val groupId: String?) : AccountsIntent
    data class Copy(val id: String) : AccountsIntent
    data class TogglePin(val id: String) : AccountsIntent
    data class Delete(val id: String) : AccountsIntent
    data object UndoDelete : AccountsIntent
    data object PurgeUnreadable : AccountsIntent
    data object Retry : AccountsIntent

    /** The new top-to-bottom order of the accounts in one section. */
    data class Reorder(val orderedIds: List<String>) : AccountsIntent
    data class SetSortOrder(val order: SortOrder) : AccountsIntent
    data class SetGroupSections(val enabled: Boolean) : AccountsIntent
    data class SetPinnedOnTop(val enabled: Boolean) : AccountsIntent
}

sealed interface AccountsEffect {
    data class Copied(val issuer: String, val clearAfterSeconds: Int) : AccountsEffect
    data class Deleted(val label: String) : AccountsEffect
    data object Purged : AccountsEffect
    data class Failed(val reason: FailureReason) : AccountsEffect
}

/** Every failure the list screen can report; each maps to one user-facing message. */
enum class FailureReason { Keystore, Storage, Clipboard, Generic }
