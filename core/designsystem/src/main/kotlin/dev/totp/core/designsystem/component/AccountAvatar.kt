package dev.totp.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.totp.core.designsystem.theme.JakartaSans
import dev.totp.core.designsystem.theme.LocalAvatarTones

/**
 * Issuer initial on a muted tone. The tone is derived from the label, so the same
 * service always gets the same colour — a fast visual anchor when scanning the list.
 */
@Composable
fun AccountAvatar(label: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val tones = LocalAvatarTones.current
    val tone = tones[Math.floorMod(label.trim().lowercase().hashCode(), tones.size)]
    val initial = label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
    Box(
        modifier
            .size(size)
            .background(tone.container, CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = tone.content,
            fontFamily = JakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}
