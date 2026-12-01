package dev.totp.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Fallback palette for devices without Material You (API < 31).
 * Neutral greys with a single restrained blue accent; contrast ≥ 4.5:1 for text.
 */
internal val NeutralLightScheme = lightColorScheme(
    primary = Color(0xFF2A5B9A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E3F7),
    onPrimaryContainer = Color(0xFF0E2A4D),
    secondary = Color(0xFF545F70),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE3EC),
    onSecondaryContainer = Color(0xFF1A2330),
    background = Color(0xFFFAFAFB),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFAFAFB),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE2E4E8),
    onSurfaceVariant = Color(0xFF45484D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F5F7),
    surfaceContainer = Color(0xFFEEEFF2),
    surfaceContainerHigh = Color(0xFFE8E9EC),
    surfaceContainerHighest = Color(0xFFE2E3E6),
    outline = Color(0xFF75787D),
    outlineVariant = Color(0xFFC5C7CC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

internal val NeutralDarkScheme = darkColorScheme(
    primary = Color(0xFFA6C8F5),
    onPrimary = Color(0xFF0B2E57),
    primaryContainer = Color(0xFF214777),
    onPrimaryContainer = Color(0xFFD6E3F7),
    secondary = Color(0xFFBCC6D6),
    onSecondary = Color(0xFF26303D),
    secondaryContainer = Color(0xFF3C4654),
    onSecondaryContainer = Color(0xFFDDE3EC),
    background = Color(0xFF111214),
    onBackground = Color(0xFFE3E3E6),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFE3E3E6),
    surfaceVariant = Color(0xFF43474D),
    onSurfaceVariant = Color(0xFFC4C6CC),
    surfaceContainerLowest = Color(0xFF0C0D0F),
    surfaceContainerLow = Color(0xFF191A1D),
    surfaceContainer = Color(0xFF1D1E21),
    surfaceContainerHigh = Color(0xFF27292C),
    surfaceContainerHighest = Color(0xFF323337),
    outline = Color(0xFF8E9197),
    outlineVariant = Color(0xFF43474D),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)
