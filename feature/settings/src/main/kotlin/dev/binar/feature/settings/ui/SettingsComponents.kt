package dev.binar.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarIconButton
import dev.binar.core.designsystem.component.BinarTextField
import dev.binar.core.designsystem.component.BinarToastHost
import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.settings.R

/** A failure the user must acknowledge, drawn with the Binar palette. */
@Composable
internal fun ProblemDialog(error: ErrorText, onDismiss: () -> Unit) {
    val c = Binar.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = c.sheet,
        tonalElevation = 0.dp,
        icon = { Icon(BinarIcons.AlertCircle, contentDescription = null, tint = c.danger, modifier = Modifier.size(24.dp)) },
        title = { Text(stringResource(error.title), style = BinarType.Title17, color = c.textPrimary) },
        text = { Text(stringResource(error.body), style = BinarType.Body14, color = c.textSecondary) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_ok), style = BinarType.Label14, color = c.accentText)
            }
        },
    )
}

/** Password input with the design's eye toggle. */
@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorDescription: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    enabled: Boolean = true,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    BinarTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = label },
        isError = isError,
        errorDescription = errorDescription,
        enabled = enabled,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            autoCorrectEnabled = false,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        trailing = {
            BinarIconButton(
                icon = if (visible) BinarIcons.EyeOff else BinarIcons.Eye,
                contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                onClick = { visible = !visible },
                tint = Binar.colors.textMuted,
                size = 40.dp,
                iconSize = 18.dp,
            )
        },
    )
}

/** Primary 52dp button that swaps its label for a spinner while [busy]. */
@Composable
internal fun BusyPrimaryButton(
    text: String,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (!busy) {
        BinarButton(text = text, onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth())
        return
    }
    val c = Binar.colors
    val busyLabel = stringResource(R.string.backup_working)
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(BinarShapes.Control)
            .background(c.accent)
            .semantics { contentDescription = busyLabel },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = c.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    }
}

/** Toast slot pinned to the bottom of a screen. */
@Composable
internal fun ToastSlot(state: SnackbarHostState, modifier: Modifier = Modifier) {
    BinarToastHost(state.currentSnackbarData, modifier)
}

/**
 * Two-column grid (CSS `grid-template-columns: auto 1fr`): every child pair is a
 * label + value; labels share the width of the widest one.
 */
@Composable
internal fun KeyValueGrid(
    modifier: Modifier = Modifier,
    columnGap: Dp = 14.dp,
    rowGap: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = columnGap.roundToPx()
        val rowSpacing = rowGap.roundToPx()
        val labels = measurables.filterIndexed { i, _ -> i % 2 == 0 }
        val values = measurables.filterIndexed { i, _ -> i % 2 == 1 }
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val labelWidth = labels.maxOfOrNull { it.maxIntrinsicWidth(constraints.maxHeight) }
            ?.coerceAtMost(constraints.maxWidth / 2) ?: 0
        val labelPlaceables = labels.map { it.measure(loose.copy(maxWidth = labelWidth)) }
        val valueWidth = (constraints.maxWidth - labelWidth - gap).coerceAtLeast(0)
        val valuePlaceables = values.map { it.measure(loose.copy(maxWidth = valueWidth)) }
        val rowHeights = labelPlaceables.indices.map { i ->
            maxOf(labelPlaceables[i].height, valuePlaceables.getOrNull(i)?.height ?: 0)
        }
        val height = rowHeights.sum() + rowSpacing * (rowHeights.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            rowHeights.forEachIndexed { i, rowHeight ->
                labelPlaceables[i].placeRelative(0, y)
                valuePlaceables.getOrNull(i)?.placeRelative(labelWidth + gap, y)
                y += rowHeight + rowSpacing
            }
        }
    }
}
