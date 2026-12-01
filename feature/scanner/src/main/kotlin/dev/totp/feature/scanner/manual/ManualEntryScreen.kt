package dev.totp.feature.scanner.manual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import dev.totp.core.designsystem.component.MessagePanel
import dev.totp.core.designsystem.component.MessageTone
import dev.totp.core.designsystem.component.SectionLabel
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
    val submit = {
        focusManager.clearFocus()
        viewModel.submit()
    }

    // Expand the advanced section automatically if an error is hidden inside it.
    LaunchedEffect(errors.period) { if (errors.period != null) advancedOpen = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manual_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.scan_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            SaveBar(
                isSaving = viewModel.isSaving,
                showFixHint = viewModel.showErrors && !viewModel.errors.isEmpty,
                onSave = submit,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MessagePanel(
                    title = stringResource(R.string.manual_help_title),
                    body = stringResource(R.string.manual_help_body),
                    tone = MessageTone.Info,
                )
                viewModel.saveError?.let { error ->
                    MessagePanel(title = stringResource(error.title), body = stringResource(error.body))
                }

                SectionLabel(stringResource(R.string.manual_section_account))
                FormField(
                    value = form.issuer,
                    onValueChange = viewModel::onIssuerChange,
                    label = stringResource(R.string.manual_issuer),
                    placeholder = stringResource(R.string.manual_issuer_placeholder),
                    icon = Icons.Outlined.Business,
                    error = errors.issuer?.let { labelErrorText(it) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
                FormField(
                    value = form.accountName,
                    onValueChange = viewModel::onAccountNameChange,
                    label = stringResource(R.string.manual_account),
                    placeholder = stringResource(R.string.manual_account_placeholder),
                    icon = Icons.Outlined.Badge,
                    error = errors.accountName?.let { labelErrorText(it) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next,
                    ),
                )

                SectionLabel(stringResource(R.string.manual_section_key))
                FormField(
                    value = form.secret,
                    onValueChange = viewModel::onSecretChange,
                    label = stringResource(R.string.manual_secret),
                    placeholder = stringResource(R.string.manual_secret_placeholder),
                    icon = Icons.Outlined.Key,
                    error = errors.secret?.let { secretErrorText(it) },
                    supporting = stringResource(R.string.manual_secret_hint),
                    tabular = true,
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailing = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                if (secretVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(
                                    if (secretVisible) R.string.manual_secret_hide else R.string.manual_secret_show,
                                ),
                            )
                        }
                    },
                    // Password type: no suggestions, nothing learned by the keyboard.
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )

                AdvancedCard(
                    form = form,
                    open = advancedOpen,
                    onToggle = { advancedOpen = !advancedOpen },
                    periodError = errors.period,
                    onAlgorithm = viewModel::onAlgorithmChange,
                    onDigits = viewModel::onDigitsChange,
                    onPeriod = viewModel::onPeriodChange,
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SaveBar(isSaving: Boolean, showFixHint: Boolean, onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showFixHint) {
                Text(
                    stringResource(R.string.manual_fix_errors),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Button(
                onClick = onSave,
                enabled = !isSaving,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().height(54.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.manual_save))
                }
            }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    error: String?,
    keyboardOptions: KeyboardOptions,
    supporting: String? = null,
    tabular: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = trailing,
        isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        textStyle = if (tabular) TotpTextStyles.Tabular.merge(MaterialTheme.typography.bodyLarge) else MaterialTheme.typography.bodyLarge,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AdvancedCard(
    form: ManualEntryForm,
    open: Boolean,
    onToggle: () -> Unit,
    periodError: PeriodError?,
    onAlgorithm: (OtpAlgorithm) -> Unit,
    onDigits: (Int) -> Unit,
    onPeriod: (String) -> Unit,
) {
    val chevron by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.manual_advanced), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.manual_advanced_summary, form.algorithm.uriName, form.digits, form.period.ifBlank { "–" }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.rotate(chevron))
            }
            AnimatedVisibility(visible = open) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                    Spacer(Modifier.height(4.dp))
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
                        shape = MaterialTheme.shapes.medium,
                        textStyle = TotpTextStyles.Tabular.merge(MaterialTheme.typography.bodyLarge),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
