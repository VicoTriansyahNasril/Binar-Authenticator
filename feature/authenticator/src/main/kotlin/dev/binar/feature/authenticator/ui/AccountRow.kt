package dev.binar.feature.authenticator.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.component.AccountAvatar
import dev.binar.core.designsystem.component.CountdownRing
import dev.binar.core.designsystem.component.EXPIRING_THRESHOLD_MILLIS
import dev.binar.core.designsystem.component.OtpCodeText
import dev.binar.core.designsystem.component.remainingMillis
import dev.binar.core.designsystem.component.spokenOtp
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.authenticator.R
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ActionWidth = 76.dp

/**
 * One code card. Tap copies (or reveals, when codes are hidden); swiping left uncovers
 * "Sematkan" and "Hapus" behind it, exactly like the design's delete board.
 */
@Composable
internal fun AccountRow(
    item: AccountItem,
    now: LongState,
    hidden: Boolean,
    open: Boolean,
    lifted: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val c = Binar.colors
    val density = LocalDensity.current
    val reveal = with(density) { (ActionWidth * 2).toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        offset.animateTo(if (open) -reveal else 0f, spring(dampingRatio = 0.9f, stiffness = 500f))
    }

    val issuer = item.issuer.ifBlank { item.accountName.ifBlank { stringResource(R.string.accounts_unnamed) } }
    val pinLabel = stringResource(if (item.isPinned) R.string.accounts_swipe_unpin else R.string.accounts_swipe_pin)
    val deleteLabel = stringResource(R.string.accounts_swipe_delete)
    val editLabel = stringResource(R.string.accounts_edit_a11y)

    Box(Modifier.fillMaxWidth()) {
        // Actions behind the card (only drawn once the card starts moving).
        if (offset.value < 0f) {
            Row(
                Modifier
                    .matchParentSize()
                    .clip(BinarShapes.Card)
                    .background(c.dangerSoft),
                horizontalArrangement = Arrangement.End,
            ) {
                SwipeAction(BinarIcons.Pin, pinLabel, c.accentSoft, c.accentText, medium = false, onClick = onTogglePin)
                SwipeAction(BinarIcons.Trash, deleteLabel, Color.Transparent, c.danger, medium = true, onClick = onDelete)
            }
        }

        val low by remember(item.periodSeconds) {
            derivedStateOf { remainingMillis(now.longValue, item.periodSeconds) <= EXPIRING_THRESHOLD_MILLIS }
        }
        val copyDescription = if (hidden) {
            stringResource(R.string.accounts_reveal_a11y, issuer)
        } else {
            stringResource(R.string.accounts_copy_a11y, issuer, spokenOtp(item.code))
        }

        Row(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .fillMaxWidth()
                .then(if (lifted) Modifier.shadow(12.dp, BinarShapes.Card) else Modifier)
                .clip(BinarShapes.Card)
                .background(c.card)
                .border(1.dp, if (low) c.expiringBorder else c.hairline, BinarShapes.Card)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !lifted,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(-reveal, 0f)) }
                    },
                    onDragStopped = { velocity ->
                        val shouldOpen = velocity < -800f || (velocity <= 800f && offset.value < -reveal / 2f)
                        onOpenChange(shouldOpen)
                        offset.animateTo(if (shouldOpen) -reveal else 0f, spring(dampingRatio = 0.9f, stiffness = 500f))
                    },
                )
                .clickable(onClick = onTap)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = copyDescription
                    onClick { onTap(); true }
                    customActions = listOf(
                        CustomAccessibilityAction(pinLabel) { onTogglePin(); true },
                        CustomAccessibilityAction(editLabel) { onEdit(); true },
                        CustomAccessibilityAction(deleteLabel) { onDelete(); true },
                    )
                }
                .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountAvatar(issuer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    Modifier.clearAndSetSemantics { },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        issuer,
                        style = BinarType.Body13.copy(fontWeight = FontWeight.Medium),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.issuer.isNotBlank() && item.accountName.isNotBlank()) {
                        Text("·", style = BinarType.Body13, color = c.textFaint)
                        Text(
                            item.accountName,
                            style = BinarType.Body13,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (hidden) {
                    Text(
                        if (item.code.length >= 8) "•••• ••••" else "••• •••",
                        style = BinarType.Code30,
                        color = c.textFaint,
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                } else {
                    OtpCodeText(
                        code = item.code,
                        style = BinarType.Code30,
                        color = if (low) c.danger else c.textPrimary,
                    )
                }
            }
            CountdownRing(now = now, periodSeconds = item.periodSeconds)
        }
    }
}

@Composable
private fun SwipeAction(
    icon: ImageVector,
    label: String,
    background: Color,
    content: Color,
    medium: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .width(ActionWidth)
            .fillMaxHeight()
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(
            label,
            style = BinarType.Caption12.copy(fontWeight = if (medium) FontWeight.Medium else FontWeight.Normal),
            color = content,
            modifier = Modifier.padding(horizontal = 4.dp),
            maxLines = 1,
        )
    }
}
