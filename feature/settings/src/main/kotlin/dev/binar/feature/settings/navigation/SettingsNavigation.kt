package dev.binar.feature.settings.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.binar.feature.settings.backup.BackupExportRoute as BackupExportScreenRoute
import dev.binar.feature.settings.backup.BackupImportRoute as BackupImportScreenRoute
import dev.binar.feature.settings.ui.SettingsRoute as SettingsScreenRoute
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

@Serializable
data object BackupExportRoute

@Serializable
data object BackupImportRoute

/** Set on the Settings entry by the export screen so Settings can confirm with a toast. */
private const val EXPORT_DONE_KEY = "backup_export_done"

fun NavController.navigateToSettings() = navigate(SettingsRoute) { launchSingleTop = true }

fun NavController.navigateToBackupExport() = navigate(BackupExportRoute) { launchSingleTop = true }

fun NavController.navigateToBackupImport() = navigate(BackupImportRoute) { launchSingleTop = true }

/** Registers Settings, Export and Import. Back = navController.popBackStack(). */
fun NavGraphBuilder.settingsScreens(navController: NavController) {
    // Only the visible screen may pop, so a double tap on back never leaves the graph.
    fun pop(entry: NavBackStackEntry) {
        if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
    }
    composable<SettingsRoute> { entry ->
        val exportDone by entry.savedStateHandle.getStateFlow(EXPORT_DONE_KEY, false).collectAsStateWithLifecycle()
        SettingsScreenRoute(
            onBack = { pop(entry) },
            onExport = { navController.navigateToBackupExport() },
            onImport = { navController.navigateToBackupImport() },
            exportSucceeded = exportDone,
            onExportNoticeShown = { entry.savedStateHandle[EXPORT_DONE_KEY] = false },
        )
    }
    composable<BackupExportRoute> { entry ->
        BackupExportScreenRoute(
            onBack = { pop(entry) },
            onSaved = {
                if (navController.currentBackStackEntry?.id == entry.id) {
                    navController.previousBackStackEntry?.savedStateHandle?.set(EXPORT_DONE_KEY, true)
                    navController.popBackStack()
                }
            },
        )
    }
    composable<BackupImportRoute> { entry ->
        BackupImportScreenRoute(onBack = { pop(entry) })
    }
}
