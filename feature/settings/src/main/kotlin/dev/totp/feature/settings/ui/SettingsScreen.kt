package dev.totp.feature.settings.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import dev.totp.core.model.ClipboardTimeout
import dev.totp.core.model.ImportSummary
import dev.totp.core.model.LockTimeout
import dev.totp.feature.settings.R

private enum class OpenDialog { None, LockTimeout, ClipboardTimeout, ExportPassword, ImportPassword }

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
                    is SettingsEffect.Message -> snackbarHostState.showSnackbar(context.getString(effect.res))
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
        onAppLockChange = viewModel::setAppLockEnabled,
        onLockTimeoutClick = { dialog = OpenDialog.LockTimeout },
        onClipboardTimeoutClick = { dialog = OpenDialog.ClipboardTimeout },
        onExportClick = { dialog = OpenDialog.ExportPassword },
        onImportClick = { openDocument.launch(arrayOf("*/*")) },
    )

    when (dialog) {
        OpenDialog.None -> Unit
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

    importResult?.let { summary ->
        AlertDialog(
            onDismissRequest = { importResult = null },
            title = { Text(stringResource(R.string.backup_import_done_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_import_done_body,
                        summary.imported,
                        summary.skippedDuplicates,
                        summary.skippedInvalid,
                    ),
                )
            },
            confirmButton = { TextButton(onClick = { importResult = null }) { Text(stringResource(R.string.dialog_ok)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    versionName: String,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onLockTimeoutClick: () -> Unit,
    onClipboardTimeoutClick: () -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader(R.string.settings_section_security)
            val lockAvailable = state.lockAvailability == LockAvailability.Available
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_lock_title)) },
                supportingContent = {
                    Text(
                        stringResource(
                            when (state.lockAvailability) {
                                LockAvailability.Available -> R.string.settings_lock_body
                                LockAvailability.NoDeviceCredential -> R.string.settings_lock_needs_credential
                                LockAvailability.Unavailable -> R.string.settings_lock_hw_unavailable
                            },
                        ),
                    )
                },
                trailingContent = {
                    Switch(
                        checked = state.settings.appLockEnabled,
                        onCheckedChange = null,
                        enabled = lockAvailable || state.settings.appLockEnabled,
                    )
                },
                modifier = Modifier.clickable(
                    enabled = lockAvailable || state.settings.appLockEnabled,
                    role = Role.Switch,
                ) { onAppLockChange(!state.settings.appLockEnabled) },
            )
            if (state.settings.appLockEnabled) {
                ValueItem(
                    title = stringResource(R.string.settings_lock_timeout),
                    value = stringResource(state.settings.lockTimeout.labelRes()),
                    onClick = onLockTimeoutClick,
                )
            }
            ValueItem(
                title = stringResource(R.string.settings_clipboard_timeout),
                value = stringResource(state.settings.clipboardTimeout.labelRes()),
                onClick = onClipboardTimeoutClick,
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_screenshot_title)) },
                supportingContent = { Text(stringResource(R.string.settings_screenshot_body)) },
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader(R.string.settings_section_backup)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_export_title)) },
                supportingContent = { Text(stringResource(R.string.settings_export_body)) },
                modifier = Modifier.clickable(onClick = onExportClick),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_import_title)) },
                supportingContent = { Text(stringResource(R.string.settings_import_body)) },
                modifier = Modifier.clickable(onClick = onImportClick),
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader(R.string.settings_section_about)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_offline_title)) },
                supportingContent = { Text(stringResource(R.string.settings_offline_body)) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_version)) },
                trailingContent = { Text(versionName, style = MaterialTheme.typography.bodyMedium) },
            )
        }
    }
}

@Composable
private fun SectionHeader(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ValueItem(title: String, value: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = { Text(value, color = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(onClick = onClick),
    )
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
                            .selectable(
                                selected = option == selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onSelect(option)
                                    onDismiss()
                                },
                            )
                            .padding(vertical = 12.dp),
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
    val tooShort = requireConfirmation && password.length < minLength
    val mismatch = requireConfirmation && password != confirm
    val valid = password.isNotEmpty() && !tooShort && !mismatch
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)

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
                    visualTransformation = transformation,
                    keyboardOptions = keyboard,
                    isError = attempted && tooShort,
                    supportingText = if (requireConfirmation) {
                        { Text(stringResource(R.string.password_too_short, minLength)) }
                    } else {
                        null
                    },
                    trailingIcon = {
                        TextButton(onClick = { visible = !visible }) {
                            Text(stringResource(if (visible) R.string.password_hide else R.string.password_show))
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
