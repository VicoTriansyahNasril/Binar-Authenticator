package dev.totp.feature.settings.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.totp.core.crypto.auth.LockAvailability
import dev.totp.core.database.backup.BackupRepository
import dev.totp.core.designsystem.component.ErrorText
import dev.totp.core.designsystem.component.IconBadge
import dev.totp.core.designsystem.component.SectionLabel
import dev.totp.core.designsystem.theme.TotpTextStyles
import dev.totp.core.designsystem.theme.supportsDynamicColor
import dev.totp.core.model.ClipboardTimeout
import dev.totp.core.model.ImportSummary
import dev.totp.core.model.LockTimeout
import dev.totp.core.model.ThemeMode
import dev.totp.feature.settings.R

private enum class OpenDialog { None, Theme, LockTimeout, ClipboardTimeout, ExportPassword, ImportPassword }

@Composable
internal fun SettingsRoute(
    versionName: String,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var dialog by rememberSaveable { mutableStateOf(OpenDialog.None) }
    var importUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var importResult by remember { mutableStateOf<ImportSummary?>(null) }
    var problem by remember { mutableStateOf<ErrorText?>(null) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
        viewModel::onExportDestination,
    )
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importUri = uri
            dialog = OpenDialog.ImportPassword
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshLockAvailability()
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is SettingsEffect.PickExportDestination -> createDocument.launch(effect.suggestedName)
                    is SettingsEffect.Notice -> snackbarHostState.showSnackbar(context.getString(effect.text))
                    is SettingsEffect.Problem -> problem = effect.error
                    is SettingsEffect.ImportFinished -> importResult = effect.summary
                }
            }
        }
    }

    SettingsScreen(
        state = state,
        versionName = versionName,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onThemeClick = { dialog = OpenDialog.Theme },
        onDynamicColorChange = viewModel::setDynamicColor,
        onAppLockChange = viewModel::setAppLockEnabled,
        onLockTimeoutClick = { dialog = OpenDialog.LockTimeout },
        onClipboardTimeoutClick = { dialog = OpenDialog.ClipboardTimeout },
        onExportClick = { dialog = OpenDialog.ExportPassword },
        onImportClick = { openDocument.launch(arrayOf("*/*")) },
    )

    when (dialog) {
        OpenDialog.None -> Unit
        OpenDialog.Theme -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = state.settings.themeMode,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setThemeMode,
            onDismiss = { dialog = OpenDialog.None },
        )
        OpenDialog.LockTimeout -> ChoiceDialog(
            title = stringResource(R.string.settings_lock_timeout),
            options = LockTimeout.entries,
            selected = state.settings.lockTimeout,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setLockTimeout,
            onDismiss = { dialog = OpenDialog.None },
        )
        OpenDialog.ClipboardTimeout -> ChoiceDialog(
            title = stringResource(R.string.settings_clipboard_timeout),
            options = ClipboardTimeout.entries,
            selected = state.settings.clipboardTimeout,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setClipboardTimeout,
            onDismiss = { dialog = OpenDialog.None },
        )
        OpenDialog.ExportPassword -> PasswordDialog(
            title = stringResource(R.string.export_dialog_title),
            body = stringResource(R.string.export_dialog_body),
            requireConfirmation = true,
            onConfirm = { password ->
                dialog = OpenDialog.None
                viewModel.startExport(password)
            },
            onDismiss = { dialog = OpenDialog.None },
        )
        OpenDialog.ImportPassword -> PasswordDialog(
            title = stringResource(R.string.import_dialog_title),
            body = stringResource(R.string.import_dialog_body),
            requireConfirmation = false,
            onConfirm = { password ->
                dialog = OpenDialog.None
                importUri?.let { viewModel.import(it, password) } ?: password.fill('\u0000')
                importUri = null
            },
            onDismiss = {
                dialog = OpenDialog.None
                importUri = null
            },
        )
    }

    if (state.backupActivity != BackupActivity.Idle) {
        ProgressDialog(
            stringResource(
                if (state.backupActivity == BackupActivity.Exporting) R.string.backup_exporting else R.string.backup_importing,
            ),
        )
    }

    problem?.let { error ->
        AlertDialog(
            onDismissRequest = { problem = null },
            icon = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(error.title)) },
            text = { Text(stringResource(error.body)) },
            confirmButton = { TextButton(onClick = { problem = null }) { Text(stringResource(R.string.dialog_ok)) } },
        )
    }

    importResult?.let { summary -> ImportResultDialog(summary, onDismiss = { importResult = null }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    versionName: String,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onThemeClick: () -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onLockTimeoutClick: () -> Unit,
    onClipboardTimeoutClick: () -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val settings = state.settings
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsGroup(R.string.settings_section_appearance) {
                    SettingsRow(
                        icon = Icons.Outlined.DarkMode,
                        title = stringResource(R.string.settings_theme),
                        value = stringResource(settings.themeMode.labelRes()),
                        onClick = onThemeClick,
                    )
                    if (supportsDynamicColor) {
                        GroupDivider()
                        SwitchRow(
                            icon = Icons.Outlined.Palette,
                            title = stringResource(R.string.settings_dynamic_color),
                            subtitle = stringResource(R.string.settings_dynamic_color_body),
                            checked = settings.dynamicColor,
                            onCheckedChange = onDynamicColorChange,
                        )
                    }
                }

                SettingsGroup(R.string.settings_section_security) {
                    val lockAvailable = state.lockAvailability == LockAvailability.Available
                    SwitchRow(
                        icon = Icons.Outlined.Fingerprint,
                        title = stringResource(R.string.settings_lock_title),
                        subtitle = stringResource(
                            when (state.lockAvailability) {
                                LockAvailability.Available -> R.string.settings_lock_body
                                LockAvailability.NoDeviceCredential -> R.string.settings_lock_needs_credential
                                LockAvailability.Unavailable -> R.string.settings_lock_hw_unavailable
                            },
                        ),
                        checked = settings.appLockEnabled,
                        // Always allow turning it off; turning on needs a device credential.
                        enabled = lockAvailable || settings.appLockEnabled,
                        onCheckedChange = onAppLockChange,
                    )
                    if (settings.appLockEnabled) {
                        GroupDivider()
                        SettingsRow(
                            icon = Icons.Outlined.Timer,
                            title = stringResource(R.string.settings_lock_timeout),
                            value = stringResource(settings.lockTimeout.labelRes()),
                            onClick = onLockTimeoutClick,
                        )
                    }
                    GroupDivider()
                    SettingsRow(
                        icon = Icons.Outlined.ContentPaste,
                        title = stringResource(R.string.settings_clipboard_timeout),
                        value = stringResource(settings.clipboardTimeout.labelRes()),
                        onClick = onClipboardTimeoutClick,
                    )
                    GroupDivider()
                    SettingsRow(
                        icon = Icons.Outlined.ScreenLockPortrait,
                        title = stringResource(R.string.settings_screenshot_title),
                        subtitle = stringResource(R.string.settings_screenshot_body),
                    )
                }

                SettingsGroup(R.string.settings_section_backup) {
                    SettingsRow(
                        icon = Icons.Outlined.FileUpload,
                        title = stringResource(R.string.settings_export_title),
                        subtitle = stringResource(R.string.settings_export_body),
                        onClick = onExportClick,
                        showChevron = true,
                    )
                    GroupDivider()
                    SettingsRow(
                        icon = Icons.Outlined.FileDownload,
                        title = stringResource(R.string.settings_import_title),
                        subtitle = stringResource(R.string.settings_import_body),
                        onClick = onImportClick,
                        showChevron = true,
                    )
                }

                SettingsGroup(R.string.settings_section_about) {
                    SettingsRow(
                        icon = Icons.Outlined.CloudOff,
                        title = stringResource(R.string.settings_offline_title),
                        subtitle = stringResource(R.string.settings_offline_body),
                    )
                    GroupDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_version),
                        value = versionName,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        SectionLabel(stringResource(title), Modifier.padding(bottom = 6.dp))
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(content = content)
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 72.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, size = 40.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (value != null && onClick != null) {
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (value != null && onClick == null) {
            Text(value, style = TotpTextStyles.Tabular.merge(MaterialTheme.typography.bodyMedium), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showChevron || (value != null && onClick != null)) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, size = 40.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup()) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .selectable(
                                selected = option == selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onSelect(option)
                                    onDismiss()
                                },
                            )
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(16.dp))
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } },
    )
}

/** Hands the password over as a CharArray; the receiver owns it and must wipe it. */
@Composable
private fun PasswordDialog(
    title: String,
    body: String,
    requireConfirmation: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }

    val minLength = BackupRepository.MIN_PASSWORD_LENGTH
    val empty = password.isEmpty()
    val tooShort = requireConfirmation && password.length < minLength
    val mismatch = requireConfirmation && password != confirm
    val valid = !empty && !tooShort && !mismatch
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)

    val passwordError = when {
        !attempted -> null
        empty -> stringResource(R.string.password_required)
        tooShort -> stringResource(R.string.password_too_short, minLength)
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(body, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    visualTransformation = transformation,
                    keyboardOptions = keyboard,
                    isError = passwordError != null,
                    supportingText = when {
                        passwordError != null -> { { Text(passwordError) } }
                        requireConfirmation -> { { Text(stringResource(R.string.password_too_short, minLength)) } }
                        else -> null
                    },
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text(stringResource(R.string.password_confirm_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        visualTransformation = transformation,
                        keyboardOptions = keyboard,
                        isError = attempted && mismatch,
                        supportingText = if (attempted && mismatch) {
                            { Text(stringResource(R.string.password_mismatch)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                attempted = true
                if (valid) {
                    val chars = password.toCharArray()
                    password = ""
                    confirm = ""
                    onConfirm(chars)
                }
            }) { Text(stringResource(R.string.dialog_continue)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } },
    )
}

@Composable
private fun ImportResultDialog(summary: ImportSummary, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import_done_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ResultLine(stringResource(R.string.backup_import_imported), summary.imported)
                ResultLine(stringResource(R.string.backup_import_duplicates), summary.skippedDuplicates)
                ResultLine(stringResource(R.string.backup_import_invalid), summary.skippedInvalid)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_ok)) } },
    )
}

@Composable
private fun ResultLine(label: String, count: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(count.toString(), style = TotpTextStyles.Tabular.merge(MaterialTheme.typography.titleSmall))
    }
}

@Composable
private fun ProgressDialog(text: String) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
                Text(text)
            }
        },
        confirmButton = {},
    )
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
