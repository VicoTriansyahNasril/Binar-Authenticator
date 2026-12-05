package dev.binar.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.binar.core.crypto.auth.LockAvailability
import dev.binar.core.designsystem.component.BinarBottomSheet
import dev.binar.core.designsystem.component.BinarSwitch
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.designsystem.component.GroupCard
import dev.binar.core.designsystem.component.NavRow
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.RadioRow
import dev.binar.core.designsystem.component.RowDivider
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.BackupStamp
import dev.binar.core.model.ClipboardTimeout
import dev.binar.core.model.LockTimeout
import dev.binar.core.model.ThemeMode
import dev.binar.feature.settings.R
import dev.binar.feature.settings.backup.BackupFormat
import kotlinx.coroutines.launch

private enum class SettingsSheet { LockTimeout, ClipboardTimeout, Theme }

@Composable
internal fun SettingsRoute(
    onBack: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    exportSucceeded: Boolean,
    onExportNoticeShown: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val toasts = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var problem by remember { mutableStateOf<ErrorText?>(null) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshLockAvailability()
        onPauseOrDispose { }
    }
    LaunchedEffect(viewModel) {
        viewModel.problems.collect { problem = it }
    }
    LaunchedEffect(exportSucceeded) {
        if (exportSucceeded) {
            // Clearing the flag re-keys this effect, so the toast runs in an outer scope.
            scope.launch { toasts.showSnackbar(context.getString(R.string.export_done)) }
            onExportNoticeShown()
        }
    }

    SettingsScreen(
        state = state,
        toasts = toasts,
        onBack = onBack,
        onAppLockChange = viewModel::setAppLockEnabled,
        onBlockScreenshotsChange = viewModel::setBlockScreenshots,
        onHideCodesChange = viewModel::setHideCodes,
        onOpenSheet = { sheet = it },
        onExport = onExport,
        onImport = onImport,
    )

    val settings = state.settings
    when (sheet) {
        null -> Unit
        SettingsSheet.LockTimeout -> ChoiceSheet(
            title = stringResource(R.string.settings_lock_timeout),
            options = LockTimeout.entries,
            selected = settings.lockTimeout,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setLockTimeout,
            onDismiss = { sheet = null },
        )
        SettingsSheet.ClipboardTimeout -> ChoiceSheet(
            title = stringResource(R.string.settings_clipboard_timeout),
            options = ClipboardTimeout.entries,
            selected = settings.clipboardTimeout,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setClipboardTimeout,
            onDismiss = { sheet = null },
        )
        SettingsSheet.Theme -> ChoiceSheet(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = settings.themeMode,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setThemeMode,
            onDismiss = { sheet = null },
        )
    }

    problem?.let { ProblemDialog(it, onDismiss = { problem = null }) }
}

@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    toasts: SnackbarHostState,
    onBack: () -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onBlockScreenshotsChange: (Boolean) -> Unit,
    onHideCodesChange: (Boolean) -> Unit,
    onOpenSheet: (SettingsSheet) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val c = Binar.colors
    val settings = state.settings
    Box(Modifier.fillMaxSize().background(c.canvas)) {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                backLabel = stringResource(R.string.settings_back),
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Overline(
                        stringResource(R.string.settings_section_security),
                        Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
                    )
                    GroupCard {
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_lock_title),
                            subtitle = stringResource(
                                when {
                                    settings.appLockEnabled -> R.string.settings_lock_body
                                    state.lockAvailability == LockAvailability.NoDeviceCredential ->
                                        R.string.settings_lock_needs_credential
                                    state.lockAvailability == LockAvailability.Unavailable ->
                                        R.string.settings_lock_hw_unavailable
                                    else -> R.string.settings_lock_body
                                },
                            ),
                            checked = settings.appLockEnabled,
                            // Stays tappable when unavailable so the dialog can explain why.
                            onCheckedChange = onAppLockChange,
                        )
                        RowDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_screenshot_title),
                            subtitle = stringResource(R.string.settings_screenshot_body),
                            checked = settings.blockScreenshots,
                            onCheckedChange = onBlockScreenshotsChange,
                        )
                        RowDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_hide_codes_title),
                            subtitle = stringResource(R.string.settings_hide_codes_body),
                            checked = settings.hideCodes,
                            onCheckedChange = onHideCodesChange,
                        )
                        RowDivider()
                        NavRow(
                            title = stringResource(R.string.settings_lock_timeout),
                            value = stringResource(settings.lockTimeout.labelRes()),
                            onClick = { onOpenSheet(SettingsSheet.LockTimeout) },
                        )
                        RowDivider()
                        NavRow(
                            title = stringResource(R.string.settings_clipboard_timeout),
                            value = stringResource(settings.clipboardTimeout.labelRes()),
                            onClick = { onOpenSheet(SettingsSheet.ClipboardTimeout) },
                        )
                        RowDivider()
                        NavRow(
                            title = stringResource(R.string.settings_theme),
                            value = stringResource(settings.themeMode.labelRes()),
                            onClick = { onOpenSheet(SettingsSheet.Theme) },
                        )
                    }

                    Overline(
                        stringResource(R.string.settings_section_backup),
                        Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
                    )
                    GroupCard {
                        NavRow(
                            title = stringResource(R.string.settings_export_title),
                            subtitle = lastBackupLabel(settings.lastBackup),
                            onClick = onExport,
                        )
                        RowDivider()
                        NavRow(title = stringResource(R.string.settings_import_title), onClick = onImport)
                    }

                    Callout(
                        text = stringResource(R.string.settings_security_note),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        ToastSlot(
            toasts,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun lastBackupLabel(stamp: BackupStamp?): String =
    if (stamp == null) {
        stringResource(R.string.settings_export_never)
    } else {
        stringResource(R.string.settings_export_last, BackupFormat.backupDate(stamp.atMillis), stamp.accountCount)
    }

/** Full-width switch row (14/16 padding) whose ripple covers the whole row. */
@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = Binar.colors
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BinarType.Label14, color = c.textPrimary)
            Text(subtitle, style = BinarType.Caption12, color = c.textMuted)
        }
        BinarSwitch(checked)
    }
}

/** Bottom sheet with a 17sp title and a radio list; picking closes it. */
@Composable
private fun <T> ChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    BinarBottomSheet(onDismiss = onDismiss) { hide ->
        Text(
            title,
            style = BinarType.Title17,
            color = Binar.colors.textPrimary,
            modifier = Modifier.padding(top = 4.dp).semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            options.forEach { option ->
                RadioRow(
                    title = label(option),
                    selected = option == selected,
                    onClick = {
                        onSelect(option)
                        hide()
                    },
                )
            }
        }
    }
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

@StringRes
private fun LockTimeout.labelRes(): Int = when (this) {
    LockTimeout.IMMEDIATELY -> R.string.settings_timeout_immediately
    LockTimeout.SECONDS_30 -> R.string.settings_timeout_30s
    LockTimeout.MINUTE_1 -> R.string.settings_timeout_1m
    LockTimeout.MINUTES_5 -> R.string.settings_timeout_5m
}

@StringRes
private fun ClipboardTimeout.labelRes(): Int = when (this) {
    ClipboardTimeout.SECONDS_15 -> R.string.settings_clipboard_15s
    ClipboardTimeout.SECONDS_30 -> R.string.settings_clipboard_30s
    ClipboardTimeout.SECONDS_60 -> R.string.settings_clipboard_60s
}
