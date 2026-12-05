package dev.binar.feature.scanner.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.binar.feature.scanner.manual.ManualEntryRoute as ManualEntryScreenRoute
import dev.binar.feature.scanner.scan.ScannerRoute as ScannerScreenRoute
import kotlinx.serialization.Serializable

@Serializable
data object ScanRoute

@Serializable
data object ManualEntryRoute

fun NavController.navigateToScanner() = navigate(ScanRoute) { launchSingleTop = true }

fun NavController.navigateToManualEntry() = navigate(ManualEntryRoute) { launchSingleTop = true }

/**
 * @param onAccountAdded called with a display label once an account is stored; the host
 * decides where to go next (features never navigate to each other directly).
 */
fun NavGraphBuilder.addAccountScreens(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onAccountAdded: (label: String) -> Unit,
) {
    composable<ScanRoute> {
        ScannerScreenRoute(onBack = onBack, onManualEntry = onManualEntry, onAccountAdded = onAccountAdded)
    }
    composable<ManualEntryRoute> {
        ManualEntryScreenRoute(onBack = onBack, onAccountAdded = onAccountAdded)
    }
}
