package dev.binar.authenticator.splash

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import dev.binar.authenticator.R
import dev.binar.core.designsystem.component.drawBinarMark
import dev.binar.core.designsystem.theme.Geist
import dev.binar.core.designsystem.theme.GeistMono
import kotlin.math.pow
import kotlin.math.sin

/*
 * The 3-second loading screen from the design package, frame for frame. The source is a
 * 1080×1920 stage; every size here is that stage scaled to the screen width.
 *   0.00–0.45 s  the b's stem draws down        0.35–1.40 s  the countdown ring runs round
 *   1.25–1.65 s  the tip ignites (+ halo)       1.55–2.30 s  "Binar" / "Authenticator" rise in
 *   1.90–3.00 s  status line + progress bar
 */
private const val DURATION_S = 3f
private val Ground = Color(0xFF0B1020)
private val Tile = Color.White
private val Main = Color(0xFF3D6BFF)
private val Glow = Color(0xFF537BFF) // main 80% + accent #A9BCFF
private val Muted = Color(0xFFA2A4AA) // white 62% over ground
private val Hair = Color(0xFF232836) // white 10% over ground

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun seg(t: Float, a: Float, b: Float) = clamp01((t - a) / (b - a))
private fun lerp(a: Float, b: Float, p: Float) = a + (b - a) * p
private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
private fun easeInOut(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
private fun easeOutBack(x: Float, s: Float): Float {
    val c = s + 1f
    return 1f + c * (x - 1f).pow(3) + s * (x - 1f).pow(2)
}

@Composable
fun BinarSplash(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val finished by rememberUpdatedState(onFinished)
    val time = remember { Animatable(0f) }
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            // No motion: show the finished frame briefly instead of animating.
            time.snapTo(DURATION_S)
            kotlinx.coroutines.delay(700)
        } else {
            time.animateTo(DURATION_S, tween((DURATION_S * 1000).toInt(), easing = LinearEasing))
        }
        finished()
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Ground)
            .clearAndSetSemantics { },
    ) {
        val density = LocalDensity.current
        val unit: Dp = maxWidth / 1080f
        val stageHeight = unit * 1920f
        // Centre the 9:16 stage vertically on taller / shorter screens.
        val top = (maxHeight - stageHeight) / 2f
        fun px(v: Float): Dp = unit * v
        fun sp(v: Float) = with(density) { (unit * v).toSp() }

        val t = time.value
        val push = lerp(1f, 1.03f, easeInOut(clamp01(t / 3f)))
        val arrive = easeOutBack(seg(t, -0.45f, 0.5f), 1.6f)
        val breathe = 1f + 0.008f * sin(t * 2.1f)
        val tileScale = lerp(0.86f, 1f, arrive) * breathe
        val tileAlpha = lerp(0.6f, 1f, clamp01(seg(t, -0.45f, 0.3f)))
        val stem = easeInOut(seg(t, -0.15f, 0.45f))
        val ring = easeInOut(seg(t, 0.35f, 1.4f))
        val pop = seg(t, 1.25f, 1.65f)
        val dot = if (pop > 0f) easeOutBack(pop, 1.8f) else 0f
        val glow = easeOut(seg(t, 1.3f, 2.3f))
        val haloR = lerp(5f, 15f, glow)
        val haloA = if (pop > 0f) (1f - glow) * 0.5f else 0f
        val name = easeOut(seg(t, 1.55f, 2.1f))
        val sub = easeOut(seg(t, 1.75f, 2.3f))
        val foot = easeOut(seg(t, 1.9f, 2.4f))
        val fill = lerp(0.04f, 1f, easeInOut(seg(t, 1.9f, 3f)))

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = push
                    scaleY = push
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, ((top + px(860f)) / maxHeight).coerceIn(0f, 1f))
                },
        ) {
            // Tile + mark
            Box(
                Modifier
                    .offset(x = px(360f), y = top + px(680f))
                    .size(px(360f))
                    .graphicsLayer {
                        scaleX = tileScale
                        scaleY = tileScale
                        alpha = tileAlpha
                    }
                    .shadow(px(30f), RoundedCornerShape(px(85f)), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(px(85f)))
                    .background(Tile),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(px(280f))) {
                    drawBinarMark(
                        stroke = Ground,
                        dot = Main,
                        stem = stem,
                        ring = ring,
                        dotScale = dot,
                        haloRadius = haloR,
                        haloAlpha = haloA,
                        haloColor = Glow,
                    )
                }
            }
            // Name
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = top + px(1120f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(px(18f)),
            ) {
                Text(
                    stringResource(R.string.welcome_wordmark_first),
                    color = Tile,
                    fontFamily = Geist,
                    fontWeight = FontWeight.Medium,
                    fontSize = sp(132f),
                    letterSpacing = (-0.03).em,
                    lineHeight = sp(139f),
                    modifier = Modifier.graphicsLayer {
                        alpha = name
                        translationY = with(density) { px(lerp(28f, 0f, name)).toPx() }
                    },
                )
                Text(
                    stringResource(R.string.welcome_wordmark_second),
                    color = Muted,
                    fontFamily = Geist,
                    fontSize = sp(44f),
                    letterSpacing = (-0.01).em,
                    modifier = Modifier.graphicsLayer {
                        alpha = sub
                        translationY = with(density) { px(lerp(24f, 0f, sub)).toPx() }
                    },
                )
            }
        }
        // Status + progress (outside the camera push, like the source)
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .offset(y = -(top + px(200f)))
                .graphicsLayer { alpha = foot },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(px(22f)),
        ) {
            Text(
                stringResource(R.string.splash_status),
                color = Muted,
                fontFamily = GeistMono,
                fontSize = sp(30f),
                letterSpacing = 0.02.em,
                textAlign = TextAlign.Center,
            )
            Box(
                Modifier
                    .size(px(240f), px(6f))
                    .clip(RoundedCornerShape(px(3f)))
                    .background(Hair),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = fill
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(px(3f)))
                        .background(Main),
                )
            }
        }
    }
}
