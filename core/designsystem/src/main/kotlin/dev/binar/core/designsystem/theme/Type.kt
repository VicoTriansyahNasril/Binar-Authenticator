package dev.binar.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.binar.core.designsystem.R

/*
 * Geist + Geist Mono (OFL, bundled — no downloadable fonts, the app stays offline).
 * The design only uses 400 / 500 (and 600 for rare emphasis); codes are Geist Mono 500
 * with tabular figures so digits never shift when a code changes.
 */
val Geist = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
)

val GeistMono = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
)

/** Every text style the screens use, named after the design's size scale. */
object BinarType {
    private fun sans(size: Float, weight: FontWeight = FontWeight.Normal, line: Float? = null, tracking: Float = 0f) =
        TextStyle(
            fontFamily = Geist,
            fontSize = size.sp,
            fontWeight = weight,
            lineHeight = line?.let { (size * it).sp } ?: TextStyle.Default.lineHeight,
            letterSpacing = tracking.em,
        )

    private fun mono(size: Float, weight: FontWeight = FontWeight.Normal, tracking: Float = 0f) = TextStyle(
        fontFamily = GeistMono,
        fontSize = size.sp,
        fontWeight = weight,
        letterSpacing = tracking.em,
        fontFeatureSettings = "tnum",
    )

    /** "Kode 2FA Anda, hanya di perangkat ini" */
    val Display28 = sans(28f, FontWeight.Medium, 1.2f, -0.02f)
    val Headline22 = sans(22f, FontWeight.Medium, 1.25f, -0.02f)
    val Wordmark22 = sans(22f, tracking = -0.02f)
    val Title20 = sans(20f, FontWeight.Medium, 1.3f, -0.01f)
    /** Home header name. */
    val Title18 = sans(18f, FontWeight.Medium, 1.2f, -0.02f)
    /** Screen and sheet titles. */
    val Title17 = sans(17f, FontWeight.Medium, 1.3f)
    val Lead15 = sans(15f, line = 1.55f)
    val Button15 = sans(15f, FontWeight.Medium)
    val Body14 = sans(14f, line = 1.5f)
    val Label14 = sans(14f, FontWeight.Medium, 1.4f)
    val Body13 = sans(13f, line = 1.5f)
    val Label13 = sans(13f, FontWeight.Medium, 1.4f)
    val Caption12 = sans(12f, line = 1.45f)
    val Caption11 = sans(11f, line = 1.4f)

    /** Mono overline: "DISEMATKAN", "SEMUA AKUN · 5". */
    val Overline = mono(11f, tracking = 0.08f)
    val Mono13 = mono(13f)
    val Mono12 = mono(12f)
    val Mono11 = mono(11f)

    /** The live code on a card. */
    val Code30 = mono(30f, FontWeight.Medium, 0.02f).copy(lineHeight = 36.sp)
    val Code26 = mono(26f).copy(lineHeight = 32.sp)
}

private val base = Typography()

internal val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Geist, fontWeight = FontWeight.Medium),
    displayMedium = base.displayMedium.copy(fontFamily = Geist, fontWeight = FontWeight.Medium),
    displaySmall = base.displaySmall.copy(fontFamily = Geist, fontWeight = FontWeight.Medium),
    headlineLarge = base.headlineLarge.copy(fontFamily = Geist, fontWeight = FontWeight.Medium),
    headlineMedium = base.headlineMedium.copy(fontFamily = Geist, fontWeight = FontWeight.Medium),
    headlineSmall = BinarType.Headline22,
    titleLarge = BinarType.Title20,
    titleMedium = BinarType.Title17,
    titleSmall = BinarType.Label14,
    bodyLarge = BinarType.Lead15,
    bodyMedium = BinarType.Body14,
    bodySmall = BinarType.Caption12,
    labelLarge = BinarType.Label14,
    labelMedium = BinarType.Label13,
    labelSmall = BinarType.Caption11,
)

object BinarTextStyles {
    /** OTP digits; see [BinarType.Code30]. */
    val OtpCode = BinarType.Code30

    val Tabular = TextStyle(fontFamily = GeistMono, fontFeatureSettings = "tnum")
}
