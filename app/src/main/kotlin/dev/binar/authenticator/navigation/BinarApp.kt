package dev.binar.authenticator.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.binar.authenticator.lock.LockScreen
import dev.binar.authenticator.lock.LockState
import dev.binar.authenticator.onboarding.WelcomeScreen
import dev.binar.core.model.AppSettings
import dev.binar.feature.authenticator.navigation.ACCOUNT_ADDED_RESULT_KEY
import dev.binar.feature.authenticator.navigation.AccountsRoute
import dev.binar.feature.authenticator.navigation.accountsScreens
import dev.binar.feature.scanner.navigation.ManualEntryRoute
import dev.binar.feature.scanner.navigation.ScanRoute
import dev.binar.feature.scanner.navigation.addAccountScreens
import dev.binar.feature.scanner.navigation.navigateToManualEntry
import dev.binar.feature.scanner.navigation.navigateToScanner
import dev.binar.feature.settings.navigation.navigateToBackupImport
import dev.binar.feature.settings.navigation.navigateToSettings
import dev.binar.feature.settings.navigation.settingsScreens
import kotlinx.serialization.Serializable

@Serializable
data object WelcomeRoute

/** Short, plain transitions: getting to a code fast matters more than motion. */
private const val TRANSITION_MS = 120

@Composable
fun BinarApp(
    showWelcome: Boolean,
    settings: AppSettings,
    screenshotsBlocked: Boolean,
    lockState: LockState,
    lockMessage: String?,
    onUnlockRequest: (pinOnly: Boolean) -> Unit,
    onLockCancel: () -> Unit,
    onLockNow: () -> Unit,
    onCompleteOnboarding: (lockEnabled: Boolean) -> Unit,
    onExit: () -> Unit,
    consumeAutoPrompt: () -> Boolean,
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val locked = lockState != LockState.Unlocked

    LaunchedEffect(lockState) {
        if (lockState == LockState.Locked) {
            // Drop half-entered secrets / a live camera. Settings stays so an in-flight
            // export or import (system file picker) can complete after unlocking.
            navController.popBackStack(ScanRoute, inclusive = true)
            navController.popBackStack(ManualEntryRoute, inclusive = true)
            lifecycleOwner.withResumed { if (consumeAutoPrompt()) onUnlockRequest(false) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = if (showWelcome) WelcomeRoute else AccountsRoute,
            // Hidden from accessibility services while locked; the cover blocks drawing and input.
            modifier = if (locked) Modifier.clearAndSetSemantics { } else Modifier,
            enterTransition = { fadeIn(tween(TRANSITION_MS)) },
            exitTransition = { fadeOut(tween(TRANSITION_MS)) },
            popEnterTransition = { fadeIn(tween(TRANSITION_MS)) },
            popExitTransition = { fadeOut(tween(TRANSITION_MS)) },
        ) {
            composable<WelcomeRoute> {
                WelcomeScreen(
                    onStart = { lockEnabled ->
                        onCompleteOnboarding(lockEnabled)
                        navController.navigate(AccountsRoute) { popUpTo(WelcomeRoute) { inclusive = true } }
                    },
                    onRestore = { navController.navigateToBackupImport() },
                )
            }
            accountsScreens(
                navController = navController,
                onScanQr = { navController.navigateToScanner() },
                onManualEntry = { navController.navigateToManualEntry() },
                onOpenSettings = { navController.navigateToSettings() },
                onRestoreBackup = { navController.navigateToBackupImport() },
                onLockNow = onLockNow,
                onExit = onExit,
            )
            addAccountScreens(
                onBack = { navController.popBackStack() },
                onManualEntry = { navController.navigateToManualEntry() },
                onAccountAdded = { label ->
                    navController.getBackStackEntry(AccountsRoute).savedStateHandle[ACCOUNT_ADDED_RESULT_KEY] = label
                    navController.popBackStack(AccountsRoute, inclusive = false)
                },
            )
            settingsScreens(navController)
        }

        if (locked) {
            LockScreen(
                showContent = lockState == LockState.Locked,
                message = lockMessage,
                lockTimeout = settings.lockTimeout,
                screenshotsBlocked = screenshotsBlocked,
                onBiometric = { onUnlockRequest(false) },
                onUsePin = { onUnlockRequest(true) },
                onCancel = onLockCancel,
            )
        }
    }
}
