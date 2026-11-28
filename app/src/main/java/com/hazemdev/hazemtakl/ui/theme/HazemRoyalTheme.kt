package com.hazemdev.hazemtakl.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hazemdev.hazemtakl.R

object HazemRoyalColors {
    val PrimaryRed = Color(0xFFE60023)
    val DeepRed = Color(0xFFA80018)
    val DarkBg = Color(0xFF08080A)
    val SecondaryBg = Color(0xFF151519)
    val CardSurface = Color(0xFF1B1B21)
    val MetallicGold = Color(0xFFD4AF37)
    val BrightGold = Color(0xFFFFD76A)
    val PureWhite = Color(0xFFFFFFFF)
    val SecondaryText = Color(0xFFB8B8C2)
    val MutedHint = Color(0xFF6F6F7D)
    val BorderDark = Color(0xFF2B2B34)
    val SuccessGreen = Color(0xFF22C55E)
    val ErrorCrimson = Color(0xFFFF3B5C)
    val ErrorContainerDark = Color(0xFF3E0A14)
    val ErrorContentLight = Color(0xFFFFB3C0)
    val GoldContainerDark = Color(0xFF2E2408)
    val DestructiveDark = Color(0xFF3A0812)
    val RadialCenterCrimson = Color(0xFF3A000B)
    val PureBlack = Color(0xFF000000)
}

val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Medium),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold),
    Font(R.font.cairo, FontWeight.ExtraBold),
    Font(R.font.cairo, FontWeight.Black)
)

private val HazemRoyalColorScheme = darkColorScheme(
    primary = HazemRoyalColors.PrimaryRed,
    onPrimary = HazemRoyalColors.PureWhite,
    primaryContainer = HazemRoyalColors.DeepRed,
    onPrimaryContainer = HazemRoyalColors.PureWhite,
    secondary = HazemRoyalColors.MetallicGold,
    onSecondary = HazemRoyalColors.DarkBg,
    secondaryContainer = HazemRoyalColors.GoldContainerDark,
    onSecondaryContainer = HazemRoyalColors.BrightGold,
    background = HazemRoyalColors.DarkBg,
    onBackground = HazemRoyalColors.PureWhite,
    surface = HazemRoyalColors.SecondaryBg,
    onSurface = HazemRoyalColors.PureWhite,
    surfaceVariant = HazemRoyalColors.CardSurface,
    onSurfaceVariant = HazemRoyalColors.SecondaryText,
    error = HazemRoyalColors.ErrorCrimson,
    onError = HazemRoyalColors.PureWhite,
    errorContainer = HazemRoyalColors.ErrorContainerDark,
    onErrorContainer = HazemRoyalColors.ErrorContentLight,
    outline = HazemRoyalColors.BorderDark
)

val HazemRoyalTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
)

val HazemRoyalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp)
)

@Composable
fun HazemRoyalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HazemRoyalColorScheme,
        typography = HazemRoyalTypography,
        shapes = HazemRoyalShapes,
        content = content
    )
}
