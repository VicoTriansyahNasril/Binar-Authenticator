package dev.binar.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType

/** 13sp medium label above a field. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = BinarType.Label13, color = Binar.colors.textSecondary, modifier = modifier)
}

/** Red 12sp message with a 14dp alert glyph, under an invalid field. */
@Composable
fun InlineError(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            BinarIcons.AlertCircle,
            contentDescription = null,
            tint = Binar.colors.danger,
            modifier = Modifier.padding(top = 2.dp).size(14.dp),
        )
        Text(text, style = BinarType.Caption12, color = Binar.colors.danger)
    }
}

/** 48dp input, 12dp radius, 1px border that turns accent on focus and red on error. */
@Composable
fun BinarTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isError: Boolean = false,
    errorDescription: String? = null,
    textStyle: TextStyle = BinarType.Body14,
    height: Dp = 48.dp,
    containerColor: Color = Binar.colors.page,
    borderColor: Color = Binar.colors.controlBorder,
    textColor: Color = Binar.colors.textPrimary,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = Binar.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border = when {
        isError -> c.danger
        focused -> c.accent
        else -> borderColor
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(if (isError && errorDescription != null) Modifier.semantics { error(errorDescription) } else Modifier),
        enabled = enabled,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = textColor),
        cursorBrush = SolidColor(c.accent),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interaction,
        decorationBox = { inner ->
            Row(
                Modifier
                    .heightIn(min = height)
                    .clip(BinarShapes.Control)
                    .background(containerColor)
                    .border(BorderStroke(1.dp, border), BinarShapes.Control)
                    .padding(start = 14.dp, end = if (trailing != null) 4.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = textStyle, color = c.textFaint, maxLines = 1)
                    }
                    inner()
                }
                trailing?.invoke(this)
            }
        },
    )
}

private val ExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** 44×26 track, 20dp knob — the design's switch. Pair with a label via [Modifier.toggleable] on the row. */
@Composable
fun BinarSwitch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Binar.colors
    val track by animateColorAsState(if (checked) c.accent else c.switchOff, tween(200), label = "track")
    val knob by animateDpAsState(if (checked) 21.dp else 3.dp, tween(200, easing = ExpoOut), label = "knob")
    Box(
        modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(BinarShapes.Pill)
            .background(if (enabled) track else track.copy(alpha = 0.5f)),
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 3.dp)
                .size(20.dp)
                .shadow(1.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** A labelled switch row: the whole row toggles, and TalkBack reads it as one switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    titleStyle: TextStyle = BinarType.Label14,
) {
    Row(
        modifier
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = titleStyle, color = Binar.colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = BinarType.Caption12, color = Binar.colors.textMuted)
        }
        BinarSwitch(checked, enabled = enabled)
    }
}

/** Mono segmented control on a sunken track (Algoritma / Digit). */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val c = Binar.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(BinarShapes.Control)
            .background(c.sunken)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(9.dp)) else Modifier)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) c.card else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), style = BinarType.Mono13, color = if (on) c.textPrimary else c.textMuted)
            }
        }
    }
}

/** 20dp radio: a 6px accent ring when on, a 2px grey ring when off. */
@Composable
fun RadioDot(selected: Boolean, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val c = Binar.colors
    val width = if (selected) size * 0.3f else 2.dp
    Box(modifier.size(size).border(width, if (selected) c.accent else c.radioOff, CircleShape))
}

@Composable
fun RadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    minHeight: Dp = 52.dp,
    dotSize: Dp = 20.dp,
    titleStyle: TextStyle = BinarType.Label14,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(if (dotSize < 20.dp) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioDot(selected, size = dotSize)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = titleStyle, color = Binar.colors.textPrimary)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = BinarType.Caption12, color = Binar.colors.textMuted)
        }
    }
}

/** Pill chip (groups). Selected = ink, otherwise card with a hairline. */
@Composable
fun BinarChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    height: Dp = 34.dp,
    role: Role = Role.Tab,
) {
    val c = Binar.colors
    Row(
        modifier
            .height(height)
            .clip(BinarShapes.Pill)
            .background(if (selected) c.chipSelected else c.chip)
            .border(1.dp, if (selected) c.chipSelected else c.chipBorder, BinarShapes.Pill)
            .selectable(selected, role = role, onClick = onClick)
            .padding(horizontal = if (count != null) 12.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) c.onChipSelected else c.onChip
        Text(text, style = BinarType.Label13, color = fg)
        if (count != null) Text(count.toString(), style = BinarType.Mono11, color = fg.copy(alpha = 0.7f))
    }
}

/** Dashed-border "+ Grup baru" style chip. */
@Composable
fun DashedChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Binar.colors
    Box(
        modifier
            .height(36.dp)
            .clip(BinarShapes.Pill)
            .dashedBorder(c.controlBorder, 999.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BinarType.Body13, color = c.accentText)
    }
}

/** Four-segment password strength meter. */
@Composable
fun StrengthMeter(level: Int, modifier: Modifier = Modifier) {
    val c = Binar.colors
    Row(modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(4) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (index < level) c.accent else c.hairline),
            )
        }
    }
}
