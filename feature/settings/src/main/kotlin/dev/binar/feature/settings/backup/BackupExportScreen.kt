package dev.binar.feature.settings.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.binar.core.crypto.PasswordBackupCipher
import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.designsystem.component.FieldLabel
import dev.binar.core.designsystem.component.FormFooter
import dev.binar.core.designsystem.component.InlineError
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.component.StrengthMeter
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.settings.R
import dev.binar.feature.settings.ui.BusyPrimaryButton
import dev.binar.feature.settings.ui.KeyValueGrid
import dev.binar.feature.settings.ui.PasswordField
import dev.binar.feature.settings.ui.ProblemDialog

@Composable
internal fun BackupExportRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: BackupExportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var problem by remember { mutableStateOf<ErrorText?>(null) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
        viewModel::onExportDestination,
    )

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is BackupExportEffect.PickDestination -> createDocument.launch(effect.suggestedName)
                    BackupExportEffect.Saved -> onSaved()
                    is BackupExportEffect.Problem -> problem = effect.error
                }
            }
        }
    }

    BackupExportScreen(state = state, onBack = onBack, onSave = viewModel::startExport)

    problem?.let { ProblemDialog(it, onDismiss = { problem = null }) }
}

@Composable
private fun BackupExportScreen(
    state: BackupExportUiState,
    onBack: () -> Unit,
    onSave: (CharArray) -> Unit,
) {
    val c = Binar.colors
    val focus = LocalFocusManager.current
    // Plain `remember`: the password must never land in the saved-instance-state bundle.
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    val minLength = BackupRepository.MIN_PASSWORD_LENGTH
    val matches = confirm.isNotEmpty() && confirm == password
    // Only complain once the confirmation can no longer become a match by typing on.
    val mismatch = confirm.isNotEmpty() && !password.startsWith(confirm)
    val canSave = state.canExport && !state.exporting && password.length >= minLength && matches

    fun save() {
        if (!canSave) return
        focus.clearFocus()
        onSave(password.toCharArray())
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.page)
            .imePadding(),
    ) {
        ScreenTopBar(
            title = stringResource(R.string.export_title),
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
                SummaryCard(state)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val label = stringResource(R.string.export_password_label)
                    FieldLabel(label)
                    PasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = label,
                        enabled = !state.exporting,
                        imeAction = ImeAction.Next,
                        onImeAction = { focus.moveFocus(FocusDirection.Down) },
                    )
                    StrengthMeter(BackupFormat.strengthLevel(password), Modifier.padding(top = 4.dp))
                    Text(
                        strengthLine(password, minLength),
                        style = BinarType.Caption12,
                        color = c.textSecondary,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val label = stringResource(R.string.export_confirm_label)
                    val mismatchText = stringResource(R.string.export_mismatch)
                    FieldLabel(label)
                    PasswordField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = label,
                        enabled = !state.exporting,
                        isError = mismatch,
                        errorDescription = mismatchText,
                        onImeAction = ::save,
                    )
                    when {
                        matches -> MatchLine()
                        mismatch -> InlineError(mismatchText)
                    }
                }

                EncryptionCard()

                Callout(text = stringResource(R.string.export_warning), tone = CalloutTone.Warning)
            }
        }
        FormFooter {
            BusyPrimaryButton(
                text = stringResource(R.string.export_save),
                busy = state.exporting,
                enabled = canSave,
                onClick = ::save,
            )
        }
    }
}

@Composable
private fun strengthLine(password: String, minLength: Int): String {
    val level = BackupFormat.strengthLevel(password)
    if (level == 0) return stringResource(R.string.export_min_length, minLength)
    val word = stringResource(
        when (level) {
            1 -> R.string.strength_weak
            2 -> R.string.strength_fair
            3 -> R.string.strength_strong
            else -> R.string.strength_very_strong
        },
    )
    return stringResource(R.string.export_strength_line, word, password.length, minLength)
}

/** Canvas-tinted card; in dark mode canvas equals the page, so it lifts to the card tone. */
@Composable
internal fun subtleCardColor(): Color = Binar.colors.let { if (it.isDark) it.card else it.canvas }

@Composable
private fun SummaryCard(state: BackupExportUiState) {
    val c = Binar.colors
    val (title, body) = when {
        state.loadFailed -> stringResource(R.string.err_backup_io_title) to stringResource(R.string.err_backup_io_body)
        state.accountCount == null -> stringResource(R.string.export_summary_loading) to null
        state.accountCount == 0 ->
            stringResource(R.string.err_backup_empty_title) to stringResource(R.string.err_backup_empty_body)
        else -> stringResource(R.string.export_summary_count, state.accountCount) to
            stringResource(R.string.export_summary_body)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.Card)
            .background(subtleCardColor())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BinarType.Label14, color = if (state.loadFailed) c.danger else c.textPrimary)
            if (body != null) Text(body, style = BinarType.Caption12, color = c.textMuted)
        }
        if (state.canExport) {
            Text(
                stringResource(R.string.export_summary_size, BackupFormat.estimatedSizeKb(state.accountCount ?: 0)),
                style = BinarType.Mono12,
                color = c.textSecondary,
            )
        }
    }
}

@Composable
private fun MatchLine() {
    val c = Binar.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(BinarIcons.Check, contentDescription = null, tint = c.successText, modifier = Modifier.size(14.dp))
        Text(stringResource(R.string.export_match), style = BinarType.Caption12, color = c.successText)
    }
}

@Composable
private fun EncryptionCard() {
    val c = Binar.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.Card)
            .border(1.dp, c.hairline, BinarShapes.Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Overline(stringResource(R.string.export_crypto_title))
        val label = BinarType.Body13.copy(lineHeight = BinarType.Mono13.fontSize * 1.4f)
        val value = BinarType.Mono13.copy(lineHeight = label.lineHeight)
        KeyValueGrid {
            Text(stringResource(R.string.export_crypto_cipher), style = label, color = c.textMuted)
            Text(stringResource(R.string.export_crypto_cipher_value), style = value, color = c.textPrimary)
            Text(stringResource(R.string.export_crypto_kdf), style = label, color = c.textMuted)
            Text(
                stringResource(R.string.export_crypto_kdf_value, BackupFormat.groupedNumber(PasswordBackupCipher.DEFAULT_ITERATIONS)),
                style = value,
                color = c.textPrimary,
            )
            Text(stringResource(R.string.export_crypto_salt), style = label, color = c.textMuted)
            Text(stringResource(R.string.export_crypto_salt_value), style = value, color = c.textPrimary)
        }
    }
}
