package dev.totp.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's mark: a three-quarter countdown ring with a centre dot on a soft disc.
 * Same motif as the launcher icon and the live countdown, so the UI reads as one system.
 */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 112.dp) {
    val disc = MaterialTheme.colorScheme.primaryContainer
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    Box(modifier.size(size).background(disc, CircleShape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).padding(size * 0.24f)) {
            val stroke = this.size.minDimension * 0.11f
            val inset = stroke / 2
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(ring, -90f, 270f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            drawCircle(ring, radius = stroke * 0.85f)
        }
    }
}
