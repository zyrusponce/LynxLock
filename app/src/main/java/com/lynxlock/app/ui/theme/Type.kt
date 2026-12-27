package com.lynxlock.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lynxlock.app.R

val LynxSans = FontFamily(
    Font(R.font.inter_variable, FontWeight.Normal),
    Font(R.font.inter_variable, FontWeight.Medium),
    Font(R.font.inter_variable, FontWeight.SemiBold),
    Font(R.font.inter_variable, FontWeight.Bold),
)

val LynxMono = FontFamily(
    Font(R.font.jetbrains_mono_variable, FontWeight.Medium),
    Font(R.font.jetbrains_mono_variable, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_variable, FontWeight.Bold),
)

private const val TABULAR_NUMERALS = "tnum"

/** Type scale from DESIGN.md section 3. Every number-bearing style uses tabular monospace. */
object LynxText {
    val timerDisplay = TextStyle(
        fontFamily = LynxMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR_NUMERALS,
        color = FocusAmber,
    )
    val timerCompact = TextStyle(
        fontFamily = LynxMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = TABULAR_NUMERALS,
        color = FocusAmber,
    )
    val counter = TextStyle(
        fontFamily = LynxMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = TABULAR_NUMERALS,
        color = WarmIvory,
    )
    val statValue = TextStyle(
        fontFamily = LynxMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = TABULAR_NUMERALS,
        color = WarmIvory,
    )
    val code = TextStyle(
        fontFamily = LynxMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = TABULAR_NUMERALS,
        color = TextSecondary,
    )
    val display = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = WarmIvory,
    )
    val headline = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        color = WarmIvory,
    )
    val wordmark = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp,
        color = WarmIvory,
    )
    val title = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        color = WarmIvory,
    )
    val body = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        color = WarmIvory,
    )
    val reviewerBody = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
        color = WarmIvory,
    )
    val label = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    )
    val meta = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        color = TextSecondary,
    )
    val overline = TextStyle(
        fontFamily = LynxSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
        color = TextSecondary,
    )
}

val LynxTypography = Typography(
    displayLarge = LynxText.display,
    headlineMedium = LynxText.headline,
    titleMedium = LynxText.title,
    bodyLarge = LynxText.reviewerBody,
    bodyMedium = LynxText.body,
    labelLarge = LynxText.label,
    labelMedium = LynxText.meta,
    labelSmall = LynxText.overline,
)
