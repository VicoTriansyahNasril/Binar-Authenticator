package dev.binar.feature.scanner.manual

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.binar.core.crypto.Totp
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarTextField
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.Caption
import dev.binar.core.designsystem.component.FieldLabel
import dev.binar.core.designsystem.component.FormFooter
import dev.binar.core.designsystem.component.OtpCodeText
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.component.SegmentedControl
import dev.binar.core.designsystem.component.dashedBorder
import dev.binar.core.designsystem.component.remainingMillis
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.designsystem.theme.GeistMono
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.feature.scanner.R
import dev.binar.feature.scanner.formatAnnotated
import dev.binar.feature.scanner.styledList
import kotlinx.coroutines.delay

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

@Composable
private fun ManualEntryScreen(viewModel: ManualEntryViewModel, onBack: () -> Unit) {
    val c = Binar.colors
    val form = viewModel.form
    val errors = viewModel.visibleErrors
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        viewModel.submit()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.page)
            .imePadding(),
    ) {
        ScreenTopBar(
            title = stringResource(R.string.manual_title),
            onBack = onBack,
            backLabel = stringResource(R.string.scan_back),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                LabeledField(stringResource(R.string.manual_issuer), errors.issuer?.let { AnnotatedString(labelErrorText(it)) }) {
                    BinarTextField(
                        value = form.issuer,
                        onValueChange = viewModel::onIssuerChange,
                        placeholder = stringResource(R.string.manual_issuer_placeholder),
                        isError = errors.issuer != null,
                        errorDescription = errors.issuer?.let { labelErrorText(it) },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.trackFocus(viewModel, ManualField.Issuer),
                    )
                }
                LabeledField(
                    stringResource(R.string.manual_account),
                    errors.accountName?.let { AnnotatedString(labelErrorText(it)) },
                ) {
                    BinarTextField(
                        value = form.accountName,
                        onValueChange = viewModel::onAccountNameChange,
                        placeholder = stringResource(R.string.manual_account_placeholder),
                        isError = errors.accountName != null,
                        errorDescription = errors.accountName?.let { labelErrorText(it) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.trackFocus(viewModel, ManualField.AccountName),
                    )
                }
                val secretError = errors.secret?.let { secretErrorText(it) }
                LabeledField(stringResource(R.string.manual_secret), secretError) {
                    BinarTextField(
                        value = form.secret,
                        onValueChange = viewModel::onSecretChange,
                        isError = secretError != null,
                        errorDescription = secretError?.text,
                        textStyle = SecretTextStyle,
                        visualTransformation = UppercaseTransformation,
                        // Password type: no suggestions, nothing learned by the keyboard.
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.trackFocus(viewModel, ManualField.Secret),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel(stringResource(R.string.manual_algorithm))
                    SegmentedControl(
                        options = OtpAlgorithm.entries,
                        selected = form.algorithm,
                        onSelect = viewModel::onAlgorithmChange,
                        label = { it.uriName },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FieldLabel(stringResource(R.string.manual_digits))
                        SegmentedControl(
                            options = OtpParameters.SUPPORTED_DIGITS.sorted(),
                            selected = form.digits,
                            onSelect = viewModel::onDigitsChange,
                            label = { it.toString() },
                        )
                    }
                    val periodError = errors.period?.let { periodErrorText(it) }
                    LabeledField(
                        stringResource(R.string.manual_period),
                        periodError?.let(::AnnotatedString),
                        modifier = Modifier.weight(1f),
                        spacing = 8.dp,
                    ) {
                        BinarTextField(
                            value = form.period,
                            onValueChange = viewModel::onPeriodChange,
                            isError = periodError != null,
                            errorDescription = periodError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier.trackFocus(viewModel, ManualField.Period),
                        )
                    }
                }

                PreviewCard(account = viewModel.validAccount, digits = form.digits)
            }
        }

        viewModel.saveError?.let { error ->
            Callout(
                text = stringResource(error.body),
                title = stringResource(error.title),
                tone = CalloutTone.Danger,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        FormFooter {
            BinarButton(
                text = stringResource(if (viewModel.isSaving) R.string.scan_saving else R.string.manual_save),
                onClick = submit,
                enabled = viewModel.canSave,
                modifier = Modifier.fillMaxWidth(),
            )
            Caption(stringResource(R.string.manual_footer_note))
        }
    }
}

/** Label 13sp, the control, then an inline error (which may carry mono spans). */
@Composable
private fun LabeledField(
    label: String,
    error: AnnotatedString?,
    modifier: Modifier = Modifier,
    spacing: Dp = 6.dp,
    field: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        FieldLabel(label)
        field()
        if (error != null) RichInlineError(error)
    }
}

/** Same look as the design system's InlineError, but accepts styled text. */
@Composable
private fun RichInlineError(text: AnnotatedString) {
    val c = Binar.colors
    Row(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            BinarIcons.AlertCircle,
            contentDescription = null,
            tint = c.danger,
            modifier = Modifier.padding(top = 2.dp).size(14.dp),
        )
        Text(text, style = BinarType.Caption12, color = c.danger)
    }
}

/** Dashed "PRATINJAU" card: dashes until the form is valid, then the live code. */
@Composable
private fun PreviewCard(account: NewAccount?, digits: Int) {
    val c = Binar.colors
    val code = rememberLiveCode(account)
    Row(
        Modifier
            .fillMaxWidth()
            .dashedBorder(c.controlBorder, 14.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(R.string.manual_preview_label))
            Text(stringResource(R.string.manual_preview_hint), style = BinarType.Caption12, color = c.textMuted)
        }
        if (code != null) {
            OtpCodeText(code, color = c.textPrimary, style = BinarType.Code26)
        } else {
            Text(
                if (digits == 8) "–––– ––––" else "––– –––",
                style = BinarType.Code26,
                color = c.textFaint,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/** Current code for [account], refreshed at each period boundary; null without an account. */
@Composable
private fun rememberLiveCode(account: NewAccount?): String? {
    val code by produceState<String?>(null, account) {
        if (account == null) {
            value = null
            return@produceState
        }
        while (true) {
            val now = System.currentTimeMillis()
            value = Totp.generate(account.secret, account.parameters, now).code
            delay(remainingMillis(now, account.parameters.periodSeconds))
        }
    }
    return code
}

private fun Modifier.trackFocus(viewModel: ManualEntryViewModel, field: ManualField): Modifier =
    onFocusChanged { viewModel.onFocusChange(field, it.isFocused) }

/** Base32 is case-insensitive: show it upper-case without touching what was typed. */
private val UppercaseTransformation = VisualTransformation { text ->
    TransformedText(AnnotatedString(text.text.uppercase()), OffsetMapping.Identity)
}

private val SecretTextStyle = BinarType.Body14.copy(fontFamily = GeistMono, letterSpacing = 0.04.em)

private val MonoMedium = SpanStyle(fontFamily = GeistMono, fontWeight = FontWeight.Medium)

@Composable
private fun labelErrorText(error: LabelError): String = stringResource(
    when (error) {
        LabelError.BothEmpty -> R.string.manual_error_label_required
        LabelError.TooLong -> R.string.manual_error_label_too_long
    },
)

@Composable
private fun periodErrorText(error: PeriodError): String = stringResource(
    when (error) {
        PeriodError.NotANumber -> R.string.manual_error_period_nan
        PeriodError.OutOfRange -> R.string.manual_error_period_range
    },
)

@Composable
private fun secretErrorText(error: SecretError): AnnotatedString = when (error) {
    SecretError.Required -> AnnotatedString(stringResource(R.string.manual_error_secret_required))
    is SecretError.InvalidCharacters -> formatAnnotated(
        stringResource(R.string.manual_error_secret_chars),
        styledList(error.characters.map(Char::toString), stringResource(R.string.manual_list_and), MonoMedium),
    )
    SecretError.InvalidLength -> AnnotatedString(stringResource(R.string.manual_error_secret_length))
    SecretError.TooShort -> AnnotatedString(stringResource(R.string.manual_error_secret_short))
    SecretError.TooLong -> AnnotatedString(stringResource(R.string.manual_error_secret_long))
}
