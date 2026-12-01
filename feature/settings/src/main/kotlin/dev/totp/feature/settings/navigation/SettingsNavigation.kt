package dev.totp.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.totp.feature.settings.ui.SettingsRoute as SettingsScreenRoute
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

fun NavController.navigateToSettings() = navigate(SettingsRoute) { launchSingleTop = true }

fun NavGraphBuilder.settingsScreen(versionName: String, onBack: () -> Unit) {
    composable<SettingsRoute> { SettingsScreenRoute(versionName = versionName, onBack = onBack) }
}
