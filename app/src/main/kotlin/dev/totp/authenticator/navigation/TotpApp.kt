package dev.totp.authenticator.navigation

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
import androidx.navigation.compose.rememberNavController
import dev.totp.authenticator.BuildConfig
import dev.totp.authenticator.lock.LockScreen
import dev.totp.authenticator.lock.LockState
import dev.totp.feature.authenticator.navigation.ACCOUNT_ADDED_RESULT_KEY
import dev.totp.feature.authenticator.navigation.AccountsRoute
import dev.totp.feature.authenticator.navigation.accountsScreen
import dev.totp.feature.scanner.navigation.ManualEntryRoute
import dev.totp.feature.scanner.navigation.ScanRoute
import dev.totp.feature.scanner.navigation.addAccountScreens
import dev.totp.feature.scanner.navigation.navigateToManualEntry
import dev.totp.feature.scanner.navigation.navigateToScanner
import dev.totp.feature.settings.navigation.navigateToSettings
import dev.totp.feature.settings.navigation.settingsScreen

/** Short, plain transitions: getting to a code fast matters more than motion. */
private const val TRANSITION_MS = 120

@Composable
fun TotpApp(
    lockState: LockState,
    lockMessage: String?,
    onUnlockRequest: () -> Unit,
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
            lifecycleOwner.withResumed { if (consumeAutoPrompt()) onUnlockRequest() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = AccountsRoute,
            // Hidden from accessibility services while locked; the cover blocks drawing and input.
            modifier = if (locked) Modifier.clearAndSetSemantics { } else Modifier,
            enterTransition = { fadeIn(tween(TRANSITION_MS)) },
            exitTransition = { fadeOut(tween(TRANSITION_MS)) },
            popEnterTransition = { fadeIn(tween(TRANSITION_MS)) },
            popExitTransition = { fadeOut(tween(TRANSITION_MS)) },
        ) {
            accountsScreen(
                onScanQr = { navController.navigateToScanner() },
                onManualEntry = { navController.navigateToManualEntry() },
                onOpenSettings = { navController.navigateToSettings() },
            )
            addAccountScreens(
                onBack = { navController.popBackStack() },
                onManualEntry = { navController.navigateToManualEntry() },
                onAccountAdded = { label ->
                    navController.getBackStackEntry(AccountsRoute).savedStateHandle[ACCOUNT_ADDED_RESULT_KEY] = label
                    navController.popBackStack(AccountsRoute, inclusive = false)
                },
            )
            settingsScreen(
                versionName = BuildConfig.VERSION_NAME,
                onBack = { navController.popBackStack() },
            )
        }

        if (locked) {
            LockScreen(
                showContent = lockState == LockState.Locked,
                message = lockMessage,
                onUnlock = onUnlockRequest,
            )
        }
    }
}
