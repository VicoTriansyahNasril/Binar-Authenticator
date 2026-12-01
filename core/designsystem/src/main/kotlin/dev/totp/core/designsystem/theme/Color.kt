package dev.totp.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * App palette: warm paper neutrals with a deep teal accent and a muted clay tertiary.
 * Calm enough to stare at all day, with one clear accent for actions and progress.
 * Text/background pairs are ≥ 4.5:1; codes on cards are ≥ 12:1.
 */
internal val LightScheme = lightColorScheme(
    primary = Color(0xFF0F6B60),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCBE9E2),
    onPrimaryContainer = Color(0xFF00201B),
    inversePrimary = Color(0xFF82D5C6),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE7E3),
    onSecondaryContainer = Color(0xFF07201C),
    tertiary = Color(0xFF94562F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF7DCC9),
    onTertiaryContainer = Color(0xFF341100),
    background = Color(0xFFF5F3EF),
    onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFF5F3EF),
    onSurface = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFFE5E2DB),
    onSurfaceVariant = Color(0xFF5C5A54),
    surfaceTint = Color(0xFF0F6B60),
    inverseSurface = Color(0xFF31302D),
    inverseOnSurface = Color(0xFFF3F0EA),
    surfaceBright = Color(0xFFFBFAF7),
    surfaceDim = Color(0xFFDDDAD4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFEFECE7),
    surfaceContainerHigh = Color(0xFFE9E6E0),
    surfaceContainerHighest = Color(0xFFE3E0DA),
    outline = Color(0xFF85827B),
    outlineVariant = Color(0xFFD8D4CC),
    scrim = Color(0xFF000000),
    error = Color(0xFFB3362C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADAD5),
    onErrorContainer = Color(0xFF410500),
)

internal val DarkScheme = darkColorScheme(
    primary = Color(0xFF82D5C6),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = Color(0xFFA4F2E2),
    inversePrimary = Color(0xFF0F6B60),
    secondary = Color(0xFFB0CCC6),
    onSecondary = Color(0xFF1C3530),
    secondaryContainer = Color(0xFF334B46),
    onSecondaryContainer = Color(0xFFCCE8E1),
    tertiary = Color(0xFFF2B98F),
    onTertiary = Color(0xFF512506),
    tertiaryContainer = Color(0xFF6F3A18),
    onTertiaryContainer = Color(0xFFFFDCC6),
    background = Color(0xFF141413),
    onBackground = Color(0xFFE7E3DC),
    surface = Color(0xFF141413),
    onSurface = Color(0xFFE7E3DC),
    surfaceVariant = Color(0xFF47453F),
    onSurfaceVariant = Color(0xFFC9C5BC),
    surfaceTint = Color(0xFF82D5C6),
    inverseSurface = Color(0xFFE7E3DC),
    inverseOnSurface = Color(0xFF31302D),
    surfaceBright = Color(0xFF3A3936),
    surfaceDim = Color(0xFF141413),
    surfaceContainerLowest = Color(0xFF0F0F0E),
    surfaceContainerLow = Color(0xFF1C1C1A),
    surfaceContainer = Color(0xFF21201E),
    surfaceContainerHigh = Color(0xFF2B2A28),
    surfaceContainerHighest = Color(0xFF363533),
    outline = Color(0xFF928F87),
    outlineVariant = Color(0xFF47453F),
    scrim = Color(0xFF000000),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF690100),
    errorContainer = Color(0xFF8C1D12),
    onErrorContainer = Color(0xFFFFDAD4),
)

/** Muted container/content pairs for issuer avatars. Never saturated: they sit beside codes. */
data class AvatarTone(val container: Color, val content: Color)

internal val LightAvatarTones = listOf(
    AvatarTone(Color(0xFFD3ECE6), Color(0xFF0E5249)),
    AvatarTone(Color(0xFFDCE5F4), Color(0xFF1F4A7A)),
    AvatarTone(Color(0xFFE5E0F3), Color(0xFF44397A)),
    AvatarTone(Color(0xFFF5DDE3), Color(0xFF7A2E45)),
    AvatarTone(Color(0xFFF6E0D2), Color(0xFF7A3E1D)),
    AvatarTone(Color(0xFFF2E7C9), Color(0xFF6B4E0A)),
    AvatarTone(Color(0xFFE2E9CF), Color(0xFF45561A)),
    AvatarTone(Color(0xFFE1E4E8), Color(0xFF3A4450)),
)

internal val DarkAvatarTones = listOf(
    AvatarTone(Color(0xFF1F3B36), Color(0xFFA8DDD3)),
    AvatarTone(Color(0xFF22324A), Color(0xFFB5CCEE)),
    AvatarTone(Color(0xFF2E2A45), Color(0xFFCEC5F1)),
    AvatarTone(Color(0xFF42262E), Color(0xFFF0B9C7)),
    AvatarTone(Color(0xFF452C1F), Color(0xFFF2C3A6)),
    AvatarTone(Color(0xFF3F3519), Color(0xFFEBD38E)),
    AvatarTone(Color(0xFF313A1F), Color(0xFFCBDCA0)),
    AvatarTone(Color(0xFF2A2F35), Color(0xFFC3CAD3)),
)
