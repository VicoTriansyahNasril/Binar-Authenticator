package dev.totp.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Composable
fun TotpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> NeutralDarkScheme
        else -> NeutralLightScheme
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography(), content = content)
}

object TotpTextStyles {
    /**
     * OTP digits. `tnum` gives every digit the same advance width so the code never
     * shifts horizontally when it changes; slight tracking separates similar glyphs.
     */
    val OtpCode = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.5.sp,
        fontFeatureSettings = "tnum",
    )

    val Tabular = TextStyle(fontFeatureSettings = "tnum")
}
