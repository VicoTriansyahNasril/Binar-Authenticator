package dev.binar.feature.authenticator.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.binar.feature.authenticator.edit.EditAccountRoute as EditAccountScreenRoute
import dev.binar.feature.authenticator.groups.GroupsRoute as GroupsScreenRoute
import dev.binar.feature.authenticator.ui.AccountsRoute as AccountsScreenRoute
import kotlinx.serialization.Serializable

@Serializable
data object AccountsRoute

@Serializable
data class EditAccountRoute(val accountId: String)

@Serializable
data object GroupsRoute

/** Keys on the accounts back-stack entry's SavedStateHandle for one-shot results. */
const val ACCOUNT_ADDED_RESULT_KEY = "account_added_label"
internal const val DELETE_REQUEST_RESULT_KEY = "account_delete_request"
internal const val SAVED_RESULT_KEY = "account_saved"

fun NavController.navigateToGroups() = navigate(GroupsRoute) { launchSingleTop = true }

/**
 * Registers the code list, the account editor and group management. Navigation inside
 * this feature is handled here; anything that leaves it goes through the callbacks.
 */
fun NavGraphBuilder.accountsScreens(
    navController: NavController,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    onRestoreBackup: () -> Unit,
    onLockNow: () -> Unit,
    onExit: () -> Unit,
) {
    composable<AccountsRoute> { entry ->
        AccountsScreenRoute(
            savedStateHandle = entry.savedStateHandle,
            onScanQr = onScanQr,
            onManualEntry = onManualEntry,
            onOpenSettings = onOpenSettings,
            onOpenGroups = { navController.navigateToGroups() },
            onEditAccount = { id -> navController.navigate(EditAccountRoute(id)) { launchSingleTop = true } },
            onRestoreBackup = onRestoreBackup,
            onLockNow = onLockNow,
            onExit = onExit,
        )
    }
    composable<EditAccountRoute> {
        EditAccountScreenRoute(
            onBack = { navController.popBackStack() },
            onSaved = {
                navController.getBackStackEntry(AccountsRoute).savedStateHandle[SAVED_RESULT_KEY] = true
                navController.popBackStack(AccountsRoute, inclusive = false)
            },
            onDeleteConfirmed = { id ->
                // The list owns delete + undo, so hand the request back to it.
                navController.getBackStackEntry(AccountsRoute).savedStateHandle[DELETE_REQUEST_RESULT_KEY] = id
                navController.popBackStack(AccountsRoute, inclusive = false)
            },
            onManageGroups = { navController.navigateToGroups() },
        )
    }
    composable<GroupsRoute> {
        GroupsScreenRoute(onBack = { navController.popBackStack() })
    }
}
