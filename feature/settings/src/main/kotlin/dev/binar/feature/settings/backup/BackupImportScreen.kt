package dev.binar.feature.settings.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.Caption
import dev.binar.core.designsystem.component.FieldLabel
import dev.binar.core.designsystem.component.FormFooter
import dev.binar.core.designsystem.component.IconTile
import dev.binar.core.designsystem.component.InlineError
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.RadioRow
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.DuplicatePolicy
import dev.binar.core.model.ImportSummary
import dev.binar.feature.settings.R
import dev.binar.feature.settings.ui.BusyPrimaryButton
import dev.binar.feature.settings.ui.PasswordField

@Composable
internal fun BackupImportRoute(
    onBack: () -> Unit,
    viewModel: BackupImportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        viewModel::onFilePicked,
    )
    val pick = { openDocument.launch(arrayOf("*/*")) }

    LaunchedEffect(viewModel) {
        if (viewModel.shouldAutoPick && state.file == null) {
            viewModel.onAutoPickLaunched()
            pick()
        }
    }

    BackupImportScreen(
        state = state,
        onBack = onBack,
        onPickFile = pick,
        onPasswordEdited = viewModel::onPasswordEdited,
        onDuplicatePolicy = viewModel::setDuplicatePolicy,
        onImport = viewModel::import,
    )
}

@Composable
private fun BackupImportScreen(
    state: BackupImportUiState,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onPasswordEdited: () -> Unit,
    onDuplicatePolicy: (DuplicatePolicy) -> Unit,
    onImport: (CharArray) -> Unit,
) {
    val c = Binar.colors
    val focus = LocalFocusManager.current
    // Plain `remember`: the password must never land in the saved-instance-state bundle.
    var password by remember { mutableStateOf("") }
    val done = state.result != null
    val canImport = state.file != null && password.isNotEmpty() && !state.importing && !done

    fun submit() {
        if (!canImport) return
        focus.clearFocus()
        onImport(password.toCharArray())
    }

    LaunchedEffect(done) { if (done) password = "" }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.page)
            .imePadding(),
    ) {
        ScreenTopBar(
            title = stringResource(R.string.import_title),
            onBack = onBack,
            backLabel = stringResource(R.string.settings_back),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val file = state.file
                if (file == null) {
                    PickFileCard(onPickFile)
                } else {
                    FileCard(file, onChange = onPickFile, changeEnabled = !state.importing)
                }

                if (!done) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val label = stringResource(R.string.import_password_label)
                        val rejected = stringResource(R.string.import_wrong_password)
                        FieldLabel(label)
                        PasswordField(
                            value = password,
                            onValueChange = {
                                password = it
                                onPasswordEdited()
                            },
                            label = label,
                            enabled = !state.importing,
                            isError = state.passwordRejected,
                            errorDescription = rejected,
                            onImeAction = ::submit,
                        )
                        if (state.passwordRejected) {
                            InlineError(rejected, Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                        }
                    }
                }

                val other = state.error?.takeUnless { state.passwordRejected }
                if (other != null) {
                    val text = other.toErrorText()
                    Callout(
                        title = stringResource(text.title),
                        text = stringResource(text.body),
                        tone = CalloutTone.Danger,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }

                AfterOpenCard(
                    result = state.result,
                    policy = state.duplicates,
                    enabled = !state.importing,
                    onPolicy = onDuplicatePolicy,
                )
            }
        }
        FormFooter {
            if (done) {
                BinarButton(text = stringResource(R.string.import_done), onClick = onBack, modifier = Modifier.fillMaxWidth())
            } else {
                BusyPrimaryButton(
                    text = stringResource(R.string.import_submit),
                    busy = state.importing,
                    enabled = canImport,
                    onClick = ::submit,
                )
            }
            Caption(stringResource(R.string.import_caption))
        }
    }
}

@Composable
private fun FileCard(file: PickedBackup, onChange: () -> Unit, changeEnabled: Boolean) {
    val c = Binar.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.Card)
            .background(subtleCardColor())
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileTile()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                file.name ?: stringResource(R.string.import_file_unnamed),
                style = BinarType.Mono13,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                file.sizeBytes?.let(BackupFormat::fileSize) ?: stringResource(R.string.import_size_unknown),
                style = BinarType.Caption12,
                color = c.textMuted,
            )
        }
        Text(
            stringResource(R.string.import_change),
            style = BinarType.Label13,
            color = if (changeEnabled) c.accentText else c.textFaint,
            modifier = Modifier
                .clip(BinarShapes.IconButton)
                .clickable(enabled = changeEnabled, role = Role.Button, onClick = onChange)
                .padding(8.dp),
        )
    }
}

@Composable
private fun PickFileCard(onPick: () -> Unit) {
    val c = Binar.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.Card)
            .background(subtleCardColor())
            .clickable(role = Role.Button, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileTile()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.import_pick_title), style = BinarType.Label14, color = c.textPrimary)
            Text(stringResource(R.string.import_pick_body), style = BinarType.Caption12, color = c.textMuted)
        }
        Icon(BinarIcons.Chevron, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun FileTile() {
    val c = Binar.colors
    IconTile(
        icon = BinarIcons.File,
        size = 40.dp,
        iconSize = 18.dp,
        radius = 10.dp,
        background = c.page,
        tint = c.textSecondary,
        border = c.hairline,
    )
}

@Composable
private fun AfterOpenCard(
    result: ImportSummary?,
    policy: DuplicatePolicy,
    enabled: Boolean,
    onPolicy: (DuplicatePolicy) -> Unit,
) {
    val c = Binar.colors
    val placeholder = stringResource(R.string.import_count_placeholder)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.Card)
            .border(1.dp, c.hairline, BinarShapes.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Overline(stringResource(R.string.import_after_title))
        CountRow(
            stringResource(R.string.import_new_accounts),
            result?.let { BackupFormat.newAccounts(it).toString() } ?: placeholder,
        )
        CountRow(
            stringResource(R.string.import_existing_accounts),
            result?.duplicatesFound?.toString() ?: placeholder,
        )
        if (result != null && result.skippedInvalid > 0) {
            CountRow(stringResource(R.string.import_invalid_accounts), result.skippedInvalid.toString())
        }

        if (result == null) {
            val groupLabel = stringResource(R.string.import_duplicates_label)
            Column(
                Modifier
                    .padding(top = 4.dp)
                    .semantics { contentDescription = groupLabel }
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DuplicatePolicy.entries.forEach { option ->
                    RadioRow(
                        title = stringResource(
                            when (option) {
                                DuplicatePolicy.Skip -> R.string.import_skip_duplicates
                                DuplicatePolicy.KeepBoth -> R.string.import_keep_both
                            },
                        ),
                        selected = option == policy,
                        onClick = { if (enabled) onPolicy(option) },
                        minHeight = 40.dp,
                        dotSize = 18.dp,
                        titleStyle = BinarType.Body13,
                    )
                }
            }
        } else {
            Row(
                Modifier
                    .padding(top = 4.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(BinarIcons.Check, contentDescription = null, tint = c.successText, modifier = Modifier.size(14.dp))
                Text(
                    stringResource(R.string.import_success, result.imported),
                    style = BinarType.Caption12,
                    color = c.successText,
                )
            }
        }
    }
}

@Composable
private fun CountRow(label: String, value: String) {
    val c = Binar.colors
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = BinarType.Body14, color = c.textPrimary)
        Text(value, style = BinarType.Mono13.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = c.textPrimary)
    }
}
