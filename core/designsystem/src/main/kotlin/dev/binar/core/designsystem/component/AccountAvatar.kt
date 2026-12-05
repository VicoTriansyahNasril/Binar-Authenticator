package dev.binar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.Geist

/**
 * Issuer initial on a tinted rounded square (40dp / 12dp radius on cards, 52dp / 14dp on
 * the edit screen). The tint is derived from the label, so a service keeps its colour.
 */
@Composable
fun AccountAvatar(label: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val tones = Binar.colors.avatarTones
    val tone = tones[Math.floorMod(label.trim().lowercase().hashCode(), tones.size)]
    val initial = label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
    Box(
        modifier
            .size(size)
            .background(tone.container, RoundedCornerShape(size * 0.28f))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = tone.content,
            fontFamily = Geist,
            fontWeight = FontWeight.Medium,
            fontSize = (size.value * 0.4f).sp,
        )
    }
}
