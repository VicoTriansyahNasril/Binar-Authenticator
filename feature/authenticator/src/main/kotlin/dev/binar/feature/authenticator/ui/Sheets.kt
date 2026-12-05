package dev.binar.feature.authenticator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.component.BinarBottomSheet
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.Caption
import dev.binar.core.designsystem.component.HoldToConfirmButton
import dev.binar.core.designsystem.component.RadioRow
import dev.binar.core.designsystem.component.SwitchRow
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.SortOrder
import dev.binar.feature.authenticator.R

/** "Urutkan & tampilan": sort order, view toggles and the way into group management. */
@Composable
internal fun SortSheet(
    state: AccountsUiState.Ready,
    onIntent: (AccountsIntent) -> Unit,
    onManageGroups: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Binar.colors
    BinarBottomSheet(onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetTitle(stringResource(R.string.sort_title), Modifier.padding(top = 4.dp))
            Column(Modifier.selectableGroup()) {
                SORT_OPTIONS.forEach { (order, label, hint) ->
                    RadioRow(
                        title = stringResource(label),
                        subtitle = hint?.let { stringResource(it) },
                        selected = state.sortOrder == order,
                        onClick = { onIntent(AccountsIntent.SetSortOrder(order)) },
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
            SheetTitle(stringResource(R.string.sort_view_title))
            SwitchRow(
                title = stringResource(R.string.sort_group_sections),
                checked = state.groupSections,
                onCheckedChange = { onIntent(AccountsIntent.SetGroupSections(it)) },
                titleStyle = BinarType.Body14,
                modifier = Modifier.heightIn(min = 44.dp),
            )
            SwitchRow(
                title = stringResource(R.string.sort_pinned_top),
                checked = state.pinnedOnTop,
                onCheckedChange = { onIntent(AccountsIntent.SetPinnedOnTop(it)) },
                titleStyle = BinarType.Body14,
                modifier = Modifier.heightIn(min = 44.dp),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(BinarShapes.Control)
                    .border(1.dp, c.controlBorder, BinarShapes.Control)
                    .clickable(role = Role.Button, onClick = onManageGroups)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sort_manage_groups), style = BinarType.Label14, color = c.textPrimary)
                Icon(BinarIcons.Chevron, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private val SORT_OPTIONS = listOf(
    Triple(SortOrder.MANUAL, R.string.sort_manual, R.string.sort_manual_hint),
    Triple(SortOrder.ISSUER_AZ, R.string.sort_az, R.string.sort_az_hint),
    Triple(SortOrder.MOST_COPIED, R.string.sort_used, R.string.sort_used_hint),
    Triple(SortOrder.NEWEST, R.string.sort_new, null),
)

/** Confirm a delete by holding for 1.5 s — a slip of the finger cannot remove a 2FA key. */
@Composable
internal fun DeleteAccountSheet(
    issuer: String,
    accountName: String,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Binar.colors
    val label = listOf(issuer, accountName).filter { it.isNotBlank() }.joinToString(" · ")
        .ifBlank { stringResource(R.string.accounts_unnamed) }
    val service = issuer.ifBlank { accountName }.ifBlank { stringResource(R.string.accounts_unnamed) }
    BinarBottomSheet(onDismiss = onDismiss, showHandle = false) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle(stringResource(R.string.delete_title, label))
            Text(stringResource(R.string.delete_body, service), style = BinarType.Body14, color = c.textSecondary)
            HoldToConfirmButton(
                idleLabel = stringResource(R.string.delete_hold),
                holdingLabel = stringResource(R.string.delete_holding),
                onConfirmed = onConfirmed,
                modifier = Modifier.padding(top = 8.dp),
            )
            BinarButton(
                stringResource(R.string.delete_cancel),
                onClick = onDismiss,
                variant = ButtonVariant.Ghost,
                modifier = Modifier.fillMaxWidth(),
            )
            Caption(stringResource(R.string.delete_note))
        }
    }
}

@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = BinarType.Title17, color = Binar.colors.textPrimary, modifier = modifier.semantics { heading() })
}
