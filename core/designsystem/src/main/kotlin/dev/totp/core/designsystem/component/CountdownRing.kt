package dev.totp.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.totp.core.designsystem.theme.TotpTextStyles

/**
 * Smooth countdown for one TOTP step.
 *
 * Recomposition budget: the arc is drawn from [now] inside the Canvas draw lambda
 * (redraw only, ~60 fps); the seconds label is the only part that recomposes, once
 * per second. Colour shifts from [normalColor] to [expiringColor] over the second
 * before the last [EXPIRING_THRESHOLD_MILLIS], also inside draw.
 */
@Composable
fun CountdownRing(
    now: LongState,
    periodSeconds: Int,
    modifier: Modifier = Modifier,
    diameter: Dp = 36.dp,
    strokeWidth: Dp = 3.dp,
    normalColor: Color = MaterialTheme.colorScheme.primary,
    expiringColor: Color = MaterialTheme.colorScheme.error,
    trackColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
) {
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val periodMillis = periodSeconds * 1000f
            val remaining = remainingMillis(now.longValue, periodSeconds)
            val fraction = remaining / periodMillis
            val blend = ((EXPIRING_THRESHOLD_MILLIS + 1000 - remaining) / 1000f).coerceIn(0f, 1f)
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                color = lerp(normalColor, expiringColor, blend),
                startAngle = -90f,
                sweepAngle = -360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        RemainingSecondsLabel(now, periodSeconds, normalColor, expiringColor)
    }
}

@Composable
private fun RemainingSecondsLabel(now: LongState, periodSeconds: Int, normal: Color, expiring: Color) {
    val seconds by remember(periodSeconds) { derivedStateOf { remainingSeconds(now.longValue, periodSeconds) } }
    Text(
        text = seconds.toString(),
        modifier = Modifier.clearAndSetSemantics { },
        style = TotpTextStyles.Tabular,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (seconds * 1000L <= EXPIRING_THRESHOLD_MILLIS) expiring else normal,
    )
}
