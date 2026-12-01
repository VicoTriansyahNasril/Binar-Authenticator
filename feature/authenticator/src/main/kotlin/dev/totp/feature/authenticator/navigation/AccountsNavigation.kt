package dev.totp.feature.authenticator.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.totp.feature.authenticator.ui.AccountsRoute as AccountsScreenRoute
import kotlinx.serialization.Serializable

@Serializable
data object AccountsRoute

/** Key on the accounts back-stack entry's SavedStateHandle: label of a just-added account. */
const val ACCOUNT_ADDED_RESULT_KEY = "account_added_label"

fun NavGraphBuilder.accountsScreen(
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    composable<AccountsRoute> { entry ->
        AccountsScreenRoute(
            savedStateHandle = entry.savedStateHandle,
            onScanQr = onScanQr,
            onManualEntry = onManualEntry,
            onOpenSettings = onOpenSettings,
        )
    }
}
