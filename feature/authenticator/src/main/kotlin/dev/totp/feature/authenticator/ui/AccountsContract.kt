package dev.totp.feature.authenticator.ui

import androidx.compose.runtime.Immutable

@Immutable
data class AccountItem(
    val id: String,
    val issuer: String,
    val accountName: String,
    val code: String,
    val periodSeconds: Int,
    val isPinned: Boolean,
)

sealed interface AccountsUiState {
    data object Loading : AccountsUiState

    @Immutable
    data class Ready(
        val query: String,
        val items: List<AccountItem>,
        val totalCount: Int,
        val unreadableCount: Int,
        val loadFailed: Boolean,
    ) : AccountsUiState
}

sealed interface AccountsIntent {
    data class QueryChanged(val query: String) : AccountsIntent
    data class Copy(val id: String) : AccountsIntent
    data class TogglePin(val id: String) : AccountsIntent
    data class Delete(val id: String) : AccountsIntent
    data object UndoDelete : AccountsIntent
    data object PurgeUnreadable : AccountsIntent
}

sealed interface AccountsEffect {
    /** [showMessage] is false when the OS already confirms the copy (Android 13+). */
    data class Copied(val clearAfterSeconds: Int, val showMessage: Boolean) : AccountsEffect
    data class Deleted(val label: String) : AccountsEffect
    data object Purged : AccountsEffect
    data class Failed(val reason: FailureReason) : AccountsEffect
}

/** Every failure the list screen can report; each maps to one user-facing message. */
enum class FailureReason { Keystore, Storage, Clipboard, Generic }
