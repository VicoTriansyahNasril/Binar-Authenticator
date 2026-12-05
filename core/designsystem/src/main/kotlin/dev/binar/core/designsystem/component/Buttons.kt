package dev.binar.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class ButtonVariant { Primary, Outline, Ghost, Link, DangerSoft }

/**
 * The design's buttons. Primary 52dp / 15sp; Outline 48dp / 14sp with a 1px control
 * border; Ghost and Link are borderless (Link in the accent text colour).
 */
@Composable
fun BinarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = when (variant) {
        ButtonVariant.Primary -> 52.dp
        ButtonVariant.Link -> 44.dp
        else -> 48.dp
    },
) {
    val c = Binar.colors
    val (background, content, border) = when (variant) {
        ButtonVariant.Primary -> Triple(if (enabled) c.accent else c.accentDisabled, c.onAccent, null)
        ButtonVariant.Outline -> Triple(Color.Transparent, c.textPrimary, BorderStroke(1.dp, c.controlBorder))
        ButtonVariant.Ghost -> Triple(Color.Transparent, c.textPrimary, null)
        ButtonVariant.Link -> Triple(Color.Transparent, c.accentText, null)
        ButtonVariant.DangerSoft -> Triple(c.dangerSoft, c.danger, null)
    }
    val style: TextStyle = when (variant) {
        ButtonVariant.Primary -> BinarType.Button15
        ButtonVariant.Link -> BinarType.Body14
        else -> BinarType.Label14
    }
    Row(
        modifier = modifier
            .height(height)
            .clip(BinarShapes.Control)
            .background(background)
            .then(if (border != null) Modifier.border(border, BinarShapes.Control) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(text, style = style, color = if (enabled || variant != ButtonVariant.Primary) content else content.copy(alpha = 0.9f))
    }
}

/** 44dp square, 10dp radius, 20dp glyph — header and toolbar actions. */
@Composable
fun BinarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Binar.colors.textSecondary,
    background: Color = Color.Transparent,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(BinarShapes.IconButton)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Destructive action that must be held for [holdMillis]: the soft red fill grows while
 * pressed and resets on release. Accessibility services get a plain click action.
 */
@Composable
fun HoldToConfirmButton(
    idleLabel: String,
    holdingLabel: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdMillis: Int = 1_500,
) {
    val c = Binar.colors
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirmed)
    var holding by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) { progress.snapTo(0f) }

    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(BinarShapes.Control)
            .background(c.dangerSoft)
            .semantics {
                role = Role.Button
                contentDescription = idleLabel
                onClick { confirm(); true }
            }
            .pointerInput(holdMillis) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    holding = true
                    job = scope.launch {
                        progress.animateTo(1f, tween(((1f - progress.value) * holdMillis).toInt(), easing = LinearEasing))
                        holding = false
                        confirm()
                    }
                    val up = waitForUpOrCancellation()
                    if (progress.value < 1f) {
                        job?.cancel()
                        holding = false
                        scope.launch { progress.animateTo(0f, tween(180)) }
                    }
                    up?.consume()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .background(c.dangerPressed),
        )
        Text(if (holding) holdingLabel else idleLabel, style = BinarType.Label14, color = c.danger)
    }
}
