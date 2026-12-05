package dev.binar.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * Binar palette, taken 1:1 from the design package (Neuronworks "Kaca" tokens):
 * porcelain surfaces, ink text, one flat blue accent. The light theme puts an ink header
 * above a porcelain sheet; the dark theme inverts it with a slightly lifted header.
 */

/** Issuer tile tint: background + letter colour. */
@Immutable
data class AvatarTone(val container: Color, val content: Color)

@Immutable
data class BinarColors(
    val isDark: Boolean,
    // Header band on the home screen
    val header: Color,
    val onHeader: Color,
    val onHeaderMuted: Color,
    val headerIcon: Color,
    val headerTile: Color,
    val headerTileMark: Color,
    val headerActive: Color,
    val searchField: Color,
    val searchFieldBorder: Color,
    // Surfaces
    val canvas: Color,
    val page: Color,
    val card: Color,
    val sheet: Color,
    val sunken: Color,
    val skeleton: Color,
    // Lines
    val hairline: Color,
    val divider: Color,
    val controlBorder: Color,
    val dragHandle: Color,
    // Text
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textFaint: Color,
    val placeholderCode: Color,
    // Accent
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val accentSoft: Color,
    val accentDisabled: Color,
    // Status
    val danger: Color,
    val dangerSoft: Color,
    val dangerPressed: Color,
    val expiringBorder: Color,
    val warningText: Color,
    val warningSoft: Color,
    val successText: Color,
    // Controls
    val switchOff: Color,
    val radioOff: Color,
    val ringTrack: Color,
    val chipSelected: Color,
    val onChipSelected: Color,
    val chip: Color,
    val chipBorder: Color,
    val onChip: Color,
    val toast: Color,
    val onToast: Color,
    val scrim: Color,
    val avatarTones: List<AvatarTone>,
)

private val Ink900 = Color(0xFF0B1020)
private val Ink600 = Color(0xFF3A4254)
private val Ink500 = Color(0xFF6B7385)
private val Ink300 = Color(0xFF9AA1B2)
private val Blue = Color(0xFF3D6BFF)
private val BlueDeep = Color(0xFF2A4FD6)
private val Red700 = Color(0xFFC0353A)

val LightBinarColors = BinarColors(
    isDark = false,
    header = Ink900,
    onHeader = Color.White,
    onHeaderMuted = Ink300,
    headerIcon = Color(0xFFC9CED9),
    headerTile = Color(0xFF1E2538),
    headerTileMark = Color.White,
    headerActive = Color(0xFF1E2538),
    searchField = Color(0xFF151A26),
    searchFieldBorder = Color(0xFF2A3145),
    canvas = Color(0xFFF6F7FA),
    page = Color.White,
    card = Color.White,
    sheet = Color.White,
    sunken = Color(0xFFF1F3F7),
    skeleton = Color(0xFFEDEFF4),
    hairline = Color(0xFFE7E9F0),
    divider = Color(0xFFF1F3F7),
    controlBorder = Color(0xFFD5D9E3),
    dragHandle = Color(0xFFD5D9E3),
    textPrimary = Ink900,
    textSecondary = Ink600,
    textMuted = Ink500,
    textFaint = Ink300,
    placeholderCode = Color(0xFFC9CED9),
    accent = Blue,
    onAccent = Color.White,
    accentText = BlueDeep,
    accentSoft = Color(0xFFEEF2FF),
    accentDisabled = Color(0xFFB9C9FF),
    danger = Red700,
    dangerSoft = Color(0xFFFDECEC),
    dangerPressed = Color(0xFFF6C9CB),
    expiringBorder = Color(0xFFE7E9F0),
    warningText = Color(0xFF8A5300),
    warningSoft = Color(0xFFFFF4E0),
    successText = Color(0xFF1F7A4D),
    switchOff = Color(0xFFD5D9E3),
    radioOff = Ink300,
    ringTrack = Color(0xFFE7E9F0),
    chipSelected = Ink900,
    onChipSelected = Color.White,
    chip = Color.White,
    chipBorder = Color(0xFFE7E9F0),
    onChip = Ink600,
    toast = Color(0xEB0B1020),
    onToast = Color.White,
    scrim = Color(0x520B1020),
    avatarTones = listOf(
        AvatarTone(Color(0xFFEEF0F4), Ink600),
        AvatarTone(Color(0xFFEEF2FF), BlueDeep),
        AvatarTone(Color(0xFFFFF4E0), Color(0xFF8A5300)),
        AvatarTone(Color(0xFFE6F4EC), Color(0xFF1F7A4D)),
        AvatarTone(Color(0xFFF3EEFF), Color(0xFF6B46C1)),
        AvatarTone(Color(0xFFFDEEF3), Color(0xFFA3375C)),
    ),
)

val DarkBinarColors = BinarColors(
    isDark = true,
    header = Color(0xFF151A26),
    onHeader = Color(0xFFEEF0F5),
    onHeaderMuted = Ink300,
    headerIcon = Color(0xFFC9CED9),
    headerTile = Color(0xFFEEF0F5),
    headerTileMark = Ink900,
    headerActive = Color(0xFF252B3A),
    searchField = Color(0xFF0B1020),
    searchFieldBorder = Color(0xFF2A3145),
    canvas = Ink900,
    page = Ink900,
    card = Color(0xFF151A26),
    sheet = Color(0xFF151A26),
    sunken = Color(0xFF1E2538),
    skeleton = Color(0xFF1E2538),
    hairline = Color(0xFF252B3A),
    divider = Color(0xFF1E2538),
    controlBorder = Color(0xFF2A3145),
    dragHandle = Color(0xFF2A3145),
    textPrimary = Color(0xFFEEF0F5),
    textSecondary = Color(0xFFC9CED9),
    textMuted = Ink300,
    textFaint = Color(0xFF6B7385),
    placeholderCode = Color(0xFF3A4254),
    accent = Color(0xFF7C9BFF),
    onAccent = Ink900,
    accentText = Color(0xFFA9BCFF),
    accentSoft = Color(0xFF1C2645),
    accentDisabled = Color(0xFF34406A),
    danger = Color(0xFFFF8A8E),
    dangerSoft = Color(0xFF2E1A20),
    dangerPressed = Color(0xFF5A2A30),
    expiringBorder = Color(0xFF5A2A30),
    warningText = Color(0xFFF3C46B),
    warningSoft = Color(0xFF3A2C12),
    successText = Color(0xFF7FD1A6),
    switchOff = Color(0xFF2A3145),
    radioOff = Color(0xFF6B7385),
    ringTrack = Color(0xFF252B3A),
    chipSelected = Color(0xFFEEF0F5),
    onChipSelected = Ink900,
    chip = Color(0xFF151A26),
    chipBorder = Color(0xFF252B3A),
    onChip = Color(0xFFC9CED9),
    toast = Color(0xFFEEF0F5),
    onToast = Ink900,
    scrim = Color(0x8C05070D),
    avatarTones = listOf(
        AvatarTone(Color(0xFF232A3A), Color(0xFFC9CED9)),
        AvatarTone(Color(0xFF1C2645), Color(0xFFA9BCFF)),
        AvatarTone(Color(0xFF3A2C12), Color(0xFFF3C46B)),
        AvatarTone(Color(0xFF15302A), Color(0xFF7FD1A6)),
        AvatarTone(Color(0xFF2A2142), Color(0xFFC7B2FF)),
        AvatarTone(Color(0xFF3A1C29), Color(0xFFF2A7C1)),
    ),
)

/** Material roles mapped onto the Binar palette so stock components (dialogs, cursors) match. */
internal fun BinarColors.toMaterial() = if (isDark) {
    darkColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = accentText,
        secondary = textSecondary, onSecondary = page, secondaryContainer = sunken, onSecondaryContainer = textPrimary,
        background = canvas, onBackground = textPrimary, surface = page, onSurface = textPrimary,
        surfaceVariant = sunken, onSurfaceVariant = textMuted, surfaceContainerLowest = page,
        surfaceContainerLow = card, surfaceContainer = card, surfaceContainerHigh = sheet, surfaceContainerHighest = sunken,
        outline = controlBorder, outlineVariant = hairline, error = danger, onError = Ink900,
        errorContainer = dangerSoft, onErrorContainer = danger, inverseSurface = toast, inverseOnSurface = onToast,
        scrim = Color.Black,
    )
} else {
    lightColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = accentText,
        secondary = textSecondary, onSecondary = page, secondaryContainer = sunken, onSecondaryContainer = textPrimary,
        background = canvas, onBackground = textPrimary, surface = page, onSurface = textPrimary,
        surfaceVariant = sunken, onSurfaceVariant = textMuted, surfaceContainerLowest = page,
        surfaceContainerLow = card, surfaceContainer = canvas, surfaceContainerHigh = sheet, surfaceContainerHighest = sunken,
        outline = controlBorder, outlineVariant = hairline, error = danger, onError = Color.White,
        errorContainer = dangerSoft, onErrorContainer = danger, inverseSurface = Ink900, inverseOnSurface = Color.White,
        scrim = Color.Black,
    )
}
