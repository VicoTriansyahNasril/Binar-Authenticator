package dev.binar.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The Binar "b-cincin" mark on a 64-unit grid: a lowercase b whose bowl is the countdown
 * ring, with the ring's tip lit blue. Stem and ring are separate paths so the splash can
 * draw them in turn.
 */
object BinarMarkGeometry {
    const val VIEWBOX = 64f
    const val STROKE = 7f
    const val DOT_X = 25f
    const val DOT_Y = 25.9f
    const val DOT_R = 5f
    val Stem: Path = PathParser().parsePathString("M18 12 V38").toPath()
    val Ring: Path = PathParser().parsePathString("M18 38 A14 14 0 1 0 25 25.9").toPath()
}

val BinarBlue = Color(0xFF3D6BFF)

/**
 * Draws the mark into the current draw scope, scaled to fill it.
 * [stem] / [ring] are draw-on progress (0..1); [dotScale] grows the tip; [halo] is an
 * expanding glow behind the tip (radius in grid units, alpha).
 */
fun DrawScope.drawBinarMark(
    stroke: Color,
    dot: Color,
    stem: Float = 1f,
    ring: Float = 1f,
    dotScale: Float = 1f,
    haloRadius: Float = 0f,
    haloAlpha: Float = 0f,
    haloColor: Color = dot,
) {
    val unit = size.minDimension / BinarMarkGeometry.VIEWBOX
    scale(unit, unit, pivot = Offset.Zero) {
        val style = Stroke(BinarMarkGeometry.STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (haloAlpha > 0f && haloRadius > 0f) {
            drawCircle(haloColor.copy(alpha = haloAlpha), haloRadius, Offset(BinarMarkGeometry.DOT_X, BinarMarkGeometry.DOT_Y))
        }
        drawPartial(BinarMarkGeometry.Stem, stem, stroke, style)
        drawPartial(BinarMarkGeometry.Ring, ring, stroke, style)
        if (dotScale > 0f) {
            drawCircle(dot, BinarMarkGeometry.DOT_R * dotScale, Offset(BinarMarkGeometry.DOT_X, BinarMarkGeometry.DOT_Y))
        }
    }
}

private fun DrawScope.drawPartial(path: Path, progress: Float, color: Color, style: Stroke) {
    when {
        progress <= 0f -> Unit
        progress >= 1f -> drawPath(path, color, style = style)
        else -> {
            val measure = PathMeasure().apply { setPath(path, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * progress, part, true)
            drawPath(part, color, style = style)
        }
    }
}

/** The bare mark, e.g. inside a tile or in a lockup. */
@Composable
fun BinarMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    stroke: Color = Color(0xFF0B1020),
    dot: Color = BinarBlue,
) {
    Canvas(modifier.size(size)) { drawBinarMark(stroke, dot) }
}

/**
 * The mark on its rounded tile (app icon look). Proportions follow the brand board:
 * 128 tile / 84 mark / radius 30; header 32 / 22 / 9; welcome 48 / 32 / 14.
 */
@Composable
fun BinarLogoTile(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    markSize: Dp = size * 0.667f,
    cornerRadius: Dp = size * 0.29f,
    background: Color = Color(0xFF0B1020),
    stroke: Color = Color.White,
    dot: Color = BinarBlue,
    contentDescription: String? = null,
) {
    Box(
        modifier
            .size(size)
            .background(background, RoundedCornerShape(cornerRadius))
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        BinarMark(size = markSize, stroke = stroke, dot = dot)
    }
}
