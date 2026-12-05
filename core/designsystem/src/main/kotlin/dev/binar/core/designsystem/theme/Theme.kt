package dev.binar.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** Radii from the design tokens: 10 icon button, 12 button/input, 14 code card, 16 group card, 20 sheet, 24 dialog. */
object BinarShapes {
    val IconButton = RoundedCornerShape(10.dp)
    val Control = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(14.dp)
    val Group = RoundedCornerShape(16.dp)
    val ContentSheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val BottomSheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val Pill = RoundedCornerShape(999.dp)
}

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val LocalBinarColors = staticCompositionLocalOf { LightBinarColors }

/** Shorthand used by every screen: `Binar.colors.accent`. */
object Binar {
    val colors: BinarColors
        @Composable @ReadOnlyComposable get() = LocalBinarColors.current
}

@Composable
fun BinarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkBinarColors else LightBinarColors
    CompositionLocalProvider(LocalBinarColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterial(),
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
