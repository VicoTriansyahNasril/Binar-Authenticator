package dev.binar.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.icon.BinarIcons
import kotlinx.coroutines.launch
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType

/** 1px dashed border (empty-state cards, "+ Grup baru"). */
fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawBehind {
    val px = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(px / 2, px / 2),
        size = androidx.compose.ui.geometry.Size(size.width - px, size.height - px),
        cornerRadius = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2)),
        style = Stroke(px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

/** Mono, tracked, muted section label: "KEAMANAN", "DISEMATKAN". */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = Binar.colors.textMuted) {
    Text(
        text = text.uppercase(),
        style = BinarType.Overline,
        color = color,
        modifier = modifier.semantics { heading() },
    )
}

/** Sub-page header: 44dp back button, 17sp title, optional trailing action. */
@Composable
fun ScreenTopBar(
    title: String?,
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier = Modifier,
    contentColor: Color = Binar.colors.textSecondary,
    titleColor: Color = Binar.colors.textPrimary,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 8.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BinarIconButton(BinarIcons.Back, backLabel, onBack, tint = contentColor)
        Box(Modifier.weight(1f)) {
            if (title != null) {
                Text(
                    title,
                    style = BinarType.Title17,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        actions()
    }
}

/** White card with a hairline and 16dp radius that holds a list of rows. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Binar.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(BinarShapes.Group)
            .background(c.card)
            .border(1.dp, c.hairline, BinarShapes.Group),
        content = content,
    )
}

/** Hairline between rows inside a [GroupCard]. */
@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Binar.colors.divider))
}

/** Tappable settings row: title (+ subtitle), trailing value, chevron. */
@Composable
fun NavRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
) {
    val c = Binar.colors
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BinarType.Label14, color = c.textPrimary)
            if (subtitle != null) Text(subtitle, style = BinarType.Caption12, color = c.textMuted)
        }
        if (value != null) Text(value, style = BinarType.Body13, color = c.textMuted)
        Icon(BinarIcons.Chevron, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(16.dp))
    }
}

enum class CalloutTone { Info, Warning, Danger }

/** Tinted note with a leading glyph (security note, password warning, QR error). */
@Composable
fun Callout(
    text: String,
    modifier: Modifier = Modifier,
    tone: CalloutTone = CalloutTone.Info,
    title: String? = null,
    icon: ImageVector = when (tone) {
        CalloutTone.Info -> BinarIcons.Shield
        CalloutTone.Warning -> BinarIcons.Warning
        CalloutTone.Danger -> BinarIcons.AlertCircle
    },
) {
    val c = Binar.colors
    val (bg, fg) = when (tone) {
        CalloutTone.Info -> c.accentSoft to c.accentText
        CalloutTone.Warning -> c.warningSoft to c.warningText
        CalloutTone.Danger -> c.dangerSoft to c.danger
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(BinarShapes.Control)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.padding(top = 1.dp).size(if (title != null) 18.dp else 16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) Text(title, style = BinarType.Body13.copy(fontWeight = FontWeight.Medium), color = fg)
            Text(text, style = if (title != null) BinarType.Body13 else BinarType.Caption12.copy(lineHeight = BinarType.Body13.lineHeight), color = fg)
        }
    }
}

/** Rounded icon square (56dp / 16dp radius on state screens, 36dp / 10dp in lists). */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 24.dp,
    radius: Dp = 16.dp,
    background: Color = Binar.colors.sunken,
    tint: Color = Binar.colors.textSecondary,
    border: Color? = null,
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(background)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(radius)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Full-screen explanation (camera denied, keystore failure): back button, a left-aligned
 * icon/title/body block centred vertically, and a stack of actions pinned to the bottom.
 */
@Composable
fun StatePage(
    icon: ImageVector,
    title: String,
    body: String,
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier = Modifier,
    iconBackground: Color = Binar.colors.sunken,
    iconTint: Color = Binar.colors.textSecondary,
    extra: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit,
) {
    val c = Binar.colors
    Column(modifier.fillMaxSize().background(c.page)) {
        ScreenTopBar(title = null, onBack = onBack, backLabel = backLabel)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            IconTile(icon, background = iconBackground, tint = iconTint)
            Text(title, style = BinarType.Headline22, color = c.textPrimary, modifier = Modifier.semantics { heading() })
            Text(body, style = BinarType.Lead15, color = c.textSecondary)
            extra()
        }
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

/** Bottom bar of a form page: hairline on top, primary action, optional caption. */
@Composable
fun FormFooter(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Binar.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(c.page)
            .drawBehind { drawLine(c.hairline, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Centered 12sp muted caption (under buttons). */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = BinarType.Caption12,
        color = Binar.colors.textMuted,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

/** The design's toast: dark (light in dark mode) bar with a check, optional action. */
@Composable
fun BinarToast(data: SnackbarData, modifier: Modifier = Modifier) {
    BinarToast(
        message = data.visuals.message,
        actionLabel = data.visuals.actionLabel,
        onAction = data::performAction,
        modifier = modifier,
    )
}

@Composable
fun BinarToast(message: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = Binar.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 44.dp)
            .clip(BinarShapes.Control)
            .background(c.toast)
            .padding(start = 14.dp, end = if (actionLabel != null) 4.dp else 14.dp, top = 12.dp, bottom = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(BinarIcons.Check, contentDescription = null, tint = c.onToast, modifier = Modifier.size(16.dp))
        Text(message, style = BinarType.Body13, color = c.onToast, modifier = Modifier.weight(1f))
        if (actionLabel != null) {
            Text(
                actionLabel,
                style = BinarType.Label13,
                color = if (c.isDark) Color(0xFF2A4FD6) else Color(0xFFA9BCFF),
                modifier = Modifier
                    .clip(BinarShapes.IconButton)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

/** Animated host for one toast at a time. */
@Composable
fun BinarToastHost(data: SnackbarData?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = data != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        if (data != null) BinarToast(data)
    }
}

/**
 * Modal sheet with the design's 24dp top radius, scrim and optional 36×4 handle.
 * [content] receives `hide`, which slides the sheet away and then calls [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BinarBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showHandle: Boolean = true,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    val c = Binar.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val hide: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = BinarShapes.BottomSheet,
        containerColor = c.sheet,
        contentColor = c.textPrimary,
        scrimColor = c.scrim,
        tonalElevation = 0.dp,
        dragHandle = if (showHandle) {
            {
                Box(
                    Modifier
                        .padding(top = 10.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.dragHandle),
                )
            }
        } else {
            null
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = if (showHandle) 14.dp else 24.dp, bottom = 28.dp),
        ) { content(hide) }
    }
}
