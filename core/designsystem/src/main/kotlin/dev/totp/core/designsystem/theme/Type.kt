package dev.totp.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.totp.core.designsystem.R

/*
 * Plus Jakarta Sans (OFL, bundled — no downloadable fonts, the app stays offline).
 * One variable file covers every weight; it has true tabular figures for the codes.
 */
@OptIn(ExperimentalTextApi::class)
private fun jakarta(weight: Int) = Font(
    resId = R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val JakartaSans = FontFamily(
    jakarta(400),
    jakarta(500),
    jakarta(600),
    jakarta(700),
)

private val base = Typography()

private fun TextStyle.jakarta(weight: FontWeight, letterSpacing: Float? = null) = copy(
    fontFamily = JakartaSans,
    fontWeight = weight,
    letterSpacing = letterSpacing?.sp ?: this.letterSpacing,
)

internal val AppTypography = Typography(
    displayLarge = base.displayLarge.jakarta(FontWeight.SemiBold, -0.5f),
    displayMedium = base.displayMedium.jakarta(FontWeight.SemiBold, -0.25f),
    displaySmall = base.displaySmall.jakarta(FontWeight.SemiBold, 0f),
    headlineLarge = base.headlineLarge.jakarta(FontWeight.SemiBold, -0.25f),
    headlineMedium = base.headlineMedium.jakarta(FontWeight.SemiBold, -0.25f),
    headlineSmall = base.headlineSmall.jakarta(FontWeight.SemiBold, 0f),
    titleLarge = base.titleLarge.jakarta(FontWeight.SemiBold, 0f),
    titleMedium = base.titleMedium.jakarta(FontWeight.SemiBold, 0f),
    titleSmall = base.titleSmall.jakarta(FontWeight.SemiBold, 0f),
    bodyLarge = base.bodyLarge.jakarta(FontWeight.Normal, 0.1f),
    bodyMedium = base.bodyMedium.jakarta(FontWeight.Normal, 0.1f),
    bodySmall = base.bodySmall.jakarta(FontWeight.Normal, 0.2f),
    labelLarge = base.labelLarge.jakarta(FontWeight.SemiBold, 0.1f),
    labelMedium = base.labelMedium.jakarta(FontWeight.SemiBold, 0.3f),
    labelSmall = base.labelSmall.jakarta(FontWeight.SemiBold, 0.4f),
)

object TotpTextStyles {
    /**
     * OTP digits. `tnum` gives every digit the same advance width so the code never
     * shifts horizontally when it changes; tracking separates similar glyphs.
     */
    val OtpCode = TextStyle(
        fontFamily = JakartaSans,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
        fontFeatureSettings = "tnum",
    )

    val Tabular = TextStyle(fontFamily = JakartaSans, fontFeatureSettings = "tnum")
}
