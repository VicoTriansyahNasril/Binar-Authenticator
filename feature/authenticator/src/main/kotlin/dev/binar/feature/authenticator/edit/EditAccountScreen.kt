package dev.binar.feature.authenticator.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.binar.core.designsystem.component.AccountAvatar
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarChip
import dev.binar.core.designsystem.component.BinarTextField
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.DashedChip
import dev.binar.core.designsystem.component.FieldLabel
import dev.binar.core.designsystem.component.InlineError
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.component.SwitchRow
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.Account
import dev.binar.core.model.AccountSource
import dev.binar.feature.authenticator.R
import dev.binar.feature.authenticator.ui.DeleteAccountSheet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun EditAccountRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleteConfirmed: (String) -> Unit,
    onManageGroups: () -> Unit,
    viewModel: EditAccountViewModel = hiltViewModel(),
) {
    var failed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditEffect.Saved -> onSaved()
                EditEffect.Failed -> failed = true
            }
        }
    }
    EditAccountScreen(viewModel, failed, onBack, onDeleteConfirmed, onManageGroups)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAccountScreen(
    vm: EditAccountViewModel,
    failed: Boolean,
    onBack: () -> Unit,
    onDeleteConfirmed: (String) -> Unit,
    onManageGroups: () -> Unit,
) {
    val c = Binar.colors
    val groups by vm.groups.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val account = vm.original

    Column(
        Modifier
            .fillMaxSize()
            .background(c.page)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        ScreenTopBar(
            title = stringResource(R.string.edit_title),
            onBack = onBack,
            backLabel = stringResource(R.string.edit_back),
        ) {
            if (account != null) {
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(BinarShapes.IconButton)
                        .clickable(enabled = !vm.saving, role = Role.Button, onClick = vm::save)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.edit_save), style = BinarType.Label14, color = c.accentText)
                }
            }
        }

        when {
            vm.missing -> Text(
                stringResource(R.string.edit_missing),
                style = BinarType.Body14,
                color = c.textMuted,
                modifier = Modifier.padding(20.dp),
            )
            account == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = c.accent)
            }
            else -> Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccountAvatar(vm.issuer.ifBlank { vm.accountName }, size = 52.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            vm.issuer.ifBlank { vm.accountName }.ifBlank { stringResource(R.string.accounts_unnamed) },
                            style = BinarType.Title17,
                            color = c.textPrimary,
                        )
                        if (vm.issuer.isNotBlank() && vm.accountName.isNotBlank()) {
                            Text(vm.accountName, style = BinarType.Body13, color = c.textMuted)
                        }
                    }
                }

                LabeledField(
                    label = stringResource(R.string.edit_issuer),
                    value = vm.issuer,
                    onChange = vm::onIssuerChange,
                    error = if (vm.issuerProblem == LabelProblem.TooLong) stringResource(R.string.edit_error_too_long) else null,
                )
                LabeledField(
                    label = stringResource(R.string.edit_account),
                    value = vm.accountName,
                    onChange = vm::onAccountNameChange,
                    error = when (vm.nameProblem) {
                        LabelProblem.BothEmpty -> if (vm.showErrors) stringResource(R.string.edit_error_label) else null
                        LabelProblem.TooLong -> stringResource(R.string.edit_error_too_long)
                        null -> null
                    },
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel(stringResource(R.string.edit_group))
                    FlowRow(
                        Modifier.selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BinarChip(
                            stringResource(R.string.edit_no_group),
                            selected = vm.groupId == null || groups.none { it.id == vm.groupId },
                            onClick = { vm.onGroupChange(null) },
                            height = 36.dp,
                            role = Role.RadioButton,
                        )
                        groups.forEach { group ->
                            BinarChip(
                                group.name,
                                selected = vm.groupId == group.id,
                                onClick = { vm.onGroupChange(group.id) },
                                height = 36.dp,
                                role = Role.RadioButton,
                            )
                        }
                        DashedChip(stringResource(R.string.edit_new_group), onClick = onManageGroups)
                    }
                }

                Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
                    SwitchRow(
                        title = stringResource(R.string.edit_pin_title),
                        subtitle = stringResource(R.string.edit_pin_body),
                        checked = vm.pinned,
                        onCheckedChange = vm::onPinnedChange,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
                }

                TokenDetails(account)

                if (failed) {
                    Callout(stringResource(R.string.accounts_error_generic), tone = CalloutTone.Danger)
                }

                BinarButton(
                    stringResource(R.string.edit_delete),
                    onClick = { confirmDelete = true },
                    variant = ButtonVariant.DangerSoft,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (confirmDelete && account != null) {
        DeleteAccountSheet(
            issuer = account.issuer,
            accountName = account.accountName,
            onConfirmed = {
                confirmDelete = false
                onDeleteConfirmed(account.id)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun LabeledField(label: String, value: String, onChange: (String) -> Unit, error: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        BinarTextField(
            value = value,
            onValueChange = onChange,
            isError = error != null,
            errorDescription = error,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        if (error != null) InlineError(error)
    }
}

@Composable
private fun TokenDetails(account: Account) {
    val c = Binar.colors
    val date = remember(account.createdAtMillis) {
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id"))
            .format(Instant.ofEpochMilli(account.createdAtMillis).atZone(ZoneId.systemDefault()))
    }
    val added = when (account.source) {
        AccountSource.QrCode -> stringResource(R.string.edit_added_qr, date)
        AccountSource.Manual -> stringResource(R.string.edit_added_manual, date)
        AccountSource.Backup -> stringResource(R.string.edit_added_backup, date)
        AccountSource.Unknown -> date
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Overline(stringResource(R.string.edit_details))
        DetailRow(stringResource(R.string.edit_algorithm), "HMAC-${account.parameters.algorithm.uriName}", mono = true)
        DetailRow(
            stringResource(R.string.edit_digits_period),
            stringResource(R.string.edit_digits_period_value, account.parameters.digits, account.parameters.periodSeconds),
            mono = true,
        )
        DetailRow(stringResource(R.string.edit_added), added, mono = false)
        DetailRow(stringResource(R.string.edit_secret), stringResource(R.string.edit_secret_value), mono = false)
    }
}

/** Two-column "label  value" line; labels share one width like the design's grid. */
@Composable
private fun DetailRow(label: String, value: String, mono: Boolean) {
    val c = Binar.colors
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = BinarType.Body13, color = c.textMuted, modifier = Modifier.weight(0.38f))
        Text(
            value,
            style = if (mono) BinarType.Mono13 else BinarType.Body13,
            color = c.textPrimary,
            modifier = Modifier.weight(0.62f),
        )
    }
}
