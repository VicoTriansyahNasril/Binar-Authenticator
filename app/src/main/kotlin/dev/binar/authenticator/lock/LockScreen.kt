package dev.binar.authenticator.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.binar.authenticator.R
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.IconTile
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.LockTimeout

/**
 * Opaque, input-blocking cover. [showContent] is false while the lock state is still
 * unknown (nothing but the canvas is drawn then, so codes never flash).
 */
@Composable
internal fun LockScreen(
    showContent: Boolean,
    message: String?,
    lockTimeout: LockTimeout,
    screenshotsBlocked: Boolean,
    onBiometric: () -> Unit,
    onUsePin: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Binar.colors
    Box(
        modifier
            .fillMaxSize()
            .background(c.canvas)
            // Swallow every touch so nothing underneath can be reached.
            .clickable(enabled = true, onClickLabel = null, role = null, indication = null, interactionSource = null) {},
    ) {
        if (!showContent) return@Box

        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 32.dp, end = 32.dp, bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            IconTile(BinarIcons.Lock, background = c.card, tint = c.textPrimary, border = c.hairline)
            Text(
                stringResource(R.string.lock_title),
                style = BinarType.Headline22,
                color = c.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                lockBody(lockTimeout),
                style = BinarType.Body14,
                color = c.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 360.dp),
            )
        }

        Box(Modifier.fillMaxSize().background(c.scrim))

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(BinarShapes.BottomSheet)
                .background(c.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.lock_sheet_title), style = BinarType.Title17, color = c.textPrimary)
            Text(stringResource(R.string.lock_sheet_subtitle), style = BinarType.Body13, color = c.textMuted)
            val sensorLabel = stringResource(R.string.lock_sensor_action)
            Box(
                Modifier
                    .padding(top = 22.dp, bottom = 10.dp)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(c.accentSoft)
                    .clickable(role = Role.Button, onClick = onBiometric)
                    .semantics { contentDescription = sensorLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(BinarIcons.Fingerprint, contentDescription = null, tint = c.accentText, modifier = Modifier.size(36.dp))
            }
            Text(
                message ?: stringResource(R.string.lock_sensor),
                style = BinarType.Body14,
                color = if (message != null) c.danger else c.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BinarButton(
                    stringResource(R.string.lock_cancel),
                    onClick = onCancel,
                    variant = ButtonVariant.Ghost,
                    modifier = Modifier.weight(1f),
                )
                BinarButton(
                    stringResource(R.string.lock_use_pin),
                    onClick = onUsePin,
                    variant = ButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                )
            }
            if (screenshotsBlocked) {
                Row(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(BinarIcons.ScreenshotBlocked, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(14.dp))
                    Text(stringResource(R.string.lock_secure_note), style = BinarType.Caption12, color = c.textMuted)
                }
            }
        }
    }
}

@Composable
private fun lockBody(timeout: LockTimeout): String = when (timeout) {
    LockTimeout.IMMEDIATELY -> stringResource(R.string.lock_body_immediately)
    LockTimeout.SECONDS_30 -> stringResource(R.string.lock_body_seconds, 30)
    LockTimeout.MINUTE_1 -> stringResource(R.string.lock_body_minutes, 1)
    LockTimeout.MINUTES_5 -> stringResource(R.string.lock_body_minutes, 5)
}
