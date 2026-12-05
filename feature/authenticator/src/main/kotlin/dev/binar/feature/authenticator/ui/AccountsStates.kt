package dev.binar.feature.authenticator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.Caption
import dev.binar.core.designsystem.component.StatePage
import dev.binar.core.designsystem.component.dashedBorder
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.authenticator.R

/** "Belum ada akun": a ghost card that shows what will appear, then the three ways in. */
@Composable
internal fun EmptyContent(onScanQr: () -> Unit, onManualEntry: () -> Unit, onRestore: () -> Unit) {
    val c = Binar.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        Column(Modifier.clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(BinarShapes.Card)
                    .background(c.card)
                    .dashedBorder(c.controlBorder, 14.dp)
                    .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(width = 120.dp, height = 10.dp).clip(RoundedCornerShape(4.dp)).background(c.skeleton))
                    Text("––– –––", style = BinarType.Code30, color = c.placeholderCode)
                }
                Canvas(Modifier.size(36.dp)) {
                    val stroke = 3.dp.toPx()
                    drawArc(
                        c.ringTrack, 0f, 360f, false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke),
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .alpha(0.6f)
                    .dashedBorder(c.hairline, 14.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.accounts_empty_title),
                style = BinarType.Title20,
                color = c.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.accounts_empty_body), style = BinarType.Body14.copy(lineHeight = BinarType.Lead15.lineHeight), color = c.textSecondary)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BinarButton(
                stringResource(R.string.accounts_empty_scan),
                onClick = onScanQr,
                icon = BinarIcons.Scan,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(BinarShapes.Control)
                    .background(c.card)
                    .border(1.dp, c.controlBorder, BinarShapes.Control)
                    .clickable(role = Role.Button, onClick = onManualEntry),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.accounts_empty_manual), style = BinarType.Button15, color = c.textPrimary)
            }
            BinarButton(
                stringResource(R.string.accounts_restore),
                onClick = onRestore,
                variant = ButtonVariant.Link,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Every row is unreadable: the device key is gone. Nothing was deleted — say so plainly. */
@Composable
internal fun KeystoreErrorPage(unreadable: Int, onBack: () -> Unit, onRestore: () -> Unit, onRetry: () -> Unit) {
    val c = Binar.colors
    StatePage(
        icon = BinarIcons.KeyBroken,
        title = stringResource(R.string.keystore_title),
        body = stringResource(R.string.keystore_body),
        onBack = onBack,
        backLabel = stringResource(R.string.keystore_back),
        iconBackground = c.dangerSoft,
        iconTint = c.danger,
        extra = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(BinarShapes.Card)
                    .background(c.dangerSoft)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(stringResource(R.string.keystore_kept_title), style = BinarType.Body13.copy(fontWeight = FontWeight.Medium), color = c.danger)
                Text(pluralStringResource(R.plurals.keystore_kept_body, unreadable, unreadable), style = BinarType.Body13, color = c.danger)
            }
            Text(stringResource(R.string.keystore_technical, KEY_ALIAS), style = BinarType.Mono11, color = c.textMuted)
        },
    ) {
        BinarButton(stringResource(R.string.accounts_restore), onClick = onRestore, modifier = Modifier.fillMaxWidth())
        BinarButton(stringResource(R.string.keystore_retry), onClick = onRetry, variant = ButtonVariant.Outline, modifier = Modifier.fillMaxWidth())
        Caption(stringResource(R.string.keystore_note), Modifier.padding(top = 4.dp))
    }
}

/** Alias of the vault key (see AndroidKeystoreCipher); shown so a bug report can name it. */
private const val KEY_ALIAS = "totp_vault_aes_gcm_v1"
