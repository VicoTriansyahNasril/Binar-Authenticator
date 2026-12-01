package dev.totp.feature.scanner.manual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.totp.core.designsystem.theme.TotpTextStyles
import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.OtpParameters
import dev.totp.feature.scanner.R

@Composable
internal fun ManualEntryRoute(
    onBack: () -> Unit,
    onAccountAdded: (String) -> Unit,
    viewModel: ManualEntryViewModel = hiltViewModel(),
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is ManualEntryEffect.Saved -> onAccountAdded(effect.label)
                }
            }
        }
    }
    ManualEntryScreen(viewModel = viewModel, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualEntryScreen(viewModel: ManualEntryViewModel, onBack: () -> Unit) {
    val form = viewModel.form
    val errors = if (viewModel.showErrors) viewModel.errors else FormErrors()
    val focusManager = LocalFocusManager.current
    var secretVisible by rememberSaveable { mutableStateOf(false) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }

    // Expand the advanced section automatically if the only error is hidden inside it.
    LaunchedEffect(errors.period) { if (errors.period != null) advancedOpen = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manual_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.scan_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = form.issuer,
                onValueChange = viewModel::onIssuerChange,
                label = { Text(stringResource(R.string.manual_issuer)) },
                isError = errors.issuer != null,
                supportingText = errors.issuer?.let { { Text(labelErrorText(it)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.accountName,
                onValueChange = viewModel::onAccountNameChange,
                label = { Text(stringResource(R.string.manual_account)) },
                isError = errors.accountName != null,
                supportingText = errors.accountName?.let { { Text(labelErrorText(it)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.secret,
                onValueChange = viewModel::onSecretChange,
                label = { Text(stringResource(R.string.manual_secret)) },
                isError = errors.secret != null,
                supportingText = errors.secret?.let { { Text(secretErrorText(it)) } },
                singleLine = true,
                textStyle = TotpTextStyles.Tabular,
                visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { secretVisible = !secretVisible }) {
                        Text(stringResource(if (secretVisible) R.string.manual_secret_hide else R.string.manual_secret_show))
                    }
                },
                // Password type: no suggestions, no learning by the keyboard.
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    viewModel.submit()
                }),
                modifier = Modifier.fillMaxWidth(),
            )

            TextButton(onClick = { advancedOpen = !advancedOpen }) {
                Text(stringResource(R.string.manual_advanced))
                Icon(
                    if (advancedOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                )
            }
            AnimatedVisibility(visible = advancedOpen) {
                AdvancedOptions(
                    form = form,
                    periodError = errors.period,
                    onAlgorithm = viewModel::onAlgorithmChange,
                    onDigits = viewModel::onDigitsChange,
                    onPeriod = viewModel::onPeriodChange,
                )
            }

            viewModel.saveErrorRes?.let {
                Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.submit()
                },
                enabled = !viewModel.isSaving,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (viewModel.isSaving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.manual_save))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AdvancedOptions(
    form: ManualEntryForm,
    periodError: PeriodError?,
    onAlgorithm: (OtpAlgorithm) -> Unit,
    onDigits: (Int) -> Unit,
    onPeriod: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.manual_advanced_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FieldLabel(stringResource(R.string.manual_algorithm))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            OtpAlgorithm.entries.forEachIndexed { index, algorithm ->
                SegmentedButton(
                    selected = form.algorithm == algorithm,
                    onClick = { onAlgorithm(algorithm) },
                    shape = SegmentedButtonDefaults.itemShape(index, OtpAlgorithm.entries.size),
                ) { Text(algorithm.uriName) }
            }
        }
        FieldLabel(stringResource(R.string.manual_digits))
        val digitOptions = OtpParameters.SUPPORTED_DIGITS.sorted()
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            digitOptions.forEachIndexed { index, digits ->
                SegmentedButton(
                    selected = form.digits == digits,
                    onClick = { onDigits(digits) },
                    shape = SegmentedButtonDefaults.itemShape(index, digitOptions.size),
                ) { Text(digits.toString()) }
            }
        }
        OutlinedTextField(
            value = form.period,
            onValueChange = onPeriod,
            label = { Text(stringResource(R.string.manual_period)) },
            isError = periodError != null,
            supportingText = periodError?.let {
                {
                    Text(
                        stringResource(
                            when (it) {
                                PeriodError.NotANumber -> R.string.manual_error_period_nan
                                PeriodError.OutOfRange -> R.string.manual_error_period_range
                            },
                        ),
                    )
                }
            },
            singleLine = true,
            textStyle = TotpTextStyles.Tabular,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun labelErrorText(error: LabelError): String = stringResource(
    when (error) {
        LabelError.BothEmpty -> R.string.manual_error_label_required
        LabelError.TooLong -> R.string.manual_error_label_too_long
    },
)

@Composable
private fun secretErrorText(error: SecretError): String = when (error) {
    SecretError.Required -> stringResource(R.string.manual_error_secret_required)
    is SecretError.InvalidCharacter -> stringResource(R.string.manual_error_secret_char, error.character.toString())
    SecretError.InvalidLength -> stringResource(R.string.manual_error_secret_length)
    SecretError.TooShort -> stringResource(R.string.manual_error_secret_short)
    SecretError.TooLong -> stringResource(R.string.manual_error_secret_long)
}
