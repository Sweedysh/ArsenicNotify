package com.arsenic.notify.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Palette Arsenic : noir pur, blanc, rouge — inspirée de l'esthétique Nothing OS. */
object ArsenicColors {
    val Black = Color(0xFF000000)
    val Card = Color(0xFF0E0E0E)
    val CardHigh = Color(0xFF171717)
    val Outline = Color(0xFF262626)
    val White = Color(0xFFFFFFFF)
    val Grey = Color(0xFF8E8E8E)
    val DimGrey = Color(0xFF4D4D4D)
    val Red = Color(0xFFD71921)
    val RedSoft = Color(0x33D71921)
}

private val Mono = FontFamily.Monospace
private val Sans = FontFamily.SansSerif

val ArsenicTypography = Typography(
    displaySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Light, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 1.2.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.4.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 10.sp, letterSpacing = 1.6.sp),
)

@Composable
fun ArsenicTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = ArsenicColors.Red,
        onPrimary = ArsenicColors.White,
        secondary = ArsenicColors.White,
        onSecondary = ArsenicColors.Black,
        tertiary = ArsenicColors.Grey,
        background = ArsenicColors.Black,
        onBackground = ArsenicColors.White,
        surface = ArsenicColors.Black,
        onSurface = ArsenicColors.White,
        surfaceVariant = ArsenicColors.CardHigh,
        onSurfaceVariant = ArsenicColors.Grey,
        surfaceContainer = ArsenicColors.Card,
        surfaceContainerHigh = ArsenicColors.CardHigh,
        surfaceContainerHighest = ArsenicColors.CardHigh,
        outline = ArsenicColors.Outline,
        outlineVariant = ArsenicColors.Outline,
        error = ArsenicColors.Red,
    )
    MaterialTheme(colorScheme = scheme, typography = ArsenicTypography) {
        // Texte blanc par défaut, même hors d'une Surface (fond noir partout).
        CompositionLocalProvider(LocalContentColor provides ArsenicColors.White, content = content)
    }
}
