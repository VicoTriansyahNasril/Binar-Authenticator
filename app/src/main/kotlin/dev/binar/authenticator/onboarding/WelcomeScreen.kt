package dev.binar.authenticator.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.binar.authenticator.R
import dev.binar.core.crypto.auth.DeviceAuthenticators
import dev.binar.core.crypto.auth.LockAvailability
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarLogoTile
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.IconTile
import dev.binar.core.designsystem.component.SwitchRow
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarType

/** First launch: what the app is, three promises, and whether to lock it with biometrics. */
@Composable
internal fun WelcomeScreen(
    onStart: (lockEnabled: Boolean) -> Unit,
    onRestore: () -> Unit,
) {
    val c = Binar.colors
    val context = LocalContext.current
    val lockAvailable = remember { DeviceAuthenticators.availability(context) == LockAvailability.Available }
    var lock by rememberSaveable { mutableStateOf(lockAvailable) }

    Column(Modifier.fillMaxSize().background(c.page)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    BinarLogoTile(
                        size = 48.dp,
                        markSize = 32.dp,
                        cornerRadius = 14.dp,
                        background = if (c.isDark) c.headerTile else c.textPrimary,
                        stroke = if (c.isDark) c.headerTileMark else androidx.compose.ui.graphics.Color.White,
                        contentDescription = stringResource(R.string.welcome_logo),
                    )
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = c.textPrimary)) {
                                append(stringResource(R.string.welcome_wordmark_first))
                            }
                            append(" ")
                            withStyle(SpanStyle(color = c.textMuted)) { append(stringResource(R.string.welcome_wordmark_second)) }
                        },
                        style = BinarType.Wordmark22,
                    )
                }
                Text(
                    stringResource(R.string.welcome_title),
                    style = BinarType.Display28,
                    color = c.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.welcome_body), style = BinarType.Lead15, color = c.textSecondary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Promise(BinarIcons.Offline, R.string.welcome_offline_title, R.string.welcome_offline_body)
                Promise(BinarIcons.Lock, R.string.welcome_encrypted_title, R.string.welcome_encrypted_body)
                Promise(BinarIcons.Download, R.string.welcome_backup_title, R.string.welcome_backup_body)
            }

            SwitchRow(
                title = stringResource(R.string.welcome_lock_title),
                subtitle = stringResource(if (lockAvailable) R.string.welcome_lock_body else R.string.welcome_lock_unavailable),
                checked = lock && lockAvailable,
                enabled = lockAvailable,
                onCheckedChange = { lock = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.hairline, dev.binar.core.designsystem.theme.BinarShapes.Card)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BinarButton(
                stringResource(R.string.welcome_start),
                onClick = { onStart(lock && lockAvailable) },
                modifier = Modifier.fillMaxWidth(),
            )
            BinarButton(
                stringResource(R.string.welcome_restore),
                onClick = onRestore,
                variant = ButtonVariant.Link,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Promise(icon: ImageVector, title: Int, body: Int) {
    val c = Binar.colors
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon, size = 36.dp, iconSize = 18.dp, radius = 10.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = BinarType.Label14, color = c.textPrimary)
            Text(stringResource(body), style = BinarType.Body13, color = c.textMuted)
        }
    }
}
