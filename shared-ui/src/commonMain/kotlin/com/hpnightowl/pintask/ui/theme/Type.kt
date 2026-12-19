package com.hpnightowl.pintask.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.hanken_grotesk_bold
import com.hpnightowl.pintask.ui.resources.hanken_grotesk_medium
import com.hpnightowl.pintask.ui.resources.hanken_grotesk_regular
import com.hpnightowl.pintask.ui.resources.hanken_grotesk_semibold
import com.hpnightowl.pintask.ui.resources.inter_medium
import com.hpnightowl.pintask.ui.resources.inter_regular
import com.hpnightowl.pintask.ui.resources.jetbrains_mono_medium
import com.hpnightowl.pintask.ui.resources.jetbrains_mono_regular
import org.jetbrains.compose.resources.Font

val HankenGrotesk: FontFamily
    @Composable get() = FontFamily(
        Font(Res.font.hanken_grotesk_regular, FontWeight.Normal),
        Font(Res.font.hanken_grotesk_medium, FontWeight.Medium),
        Font(Res.font.hanken_grotesk_semibold, FontWeight.SemiBold),
        Font(Res.font.hanken_grotesk_bold, FontWeight.Bold)
    )

val Inter: FontFamily
    @Composable get() = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium)
    )

val JetBrainsMono: FontFamily
    @Composable get() = FontFamily(
        Font(Res.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(Res.font.jetbrains_mono_medium, FontWeight.Medium)
    )

// Compose resources load fonts in composition, so the typography is built here and remembered
// rather than held in a top-level val.
@Composable
internal fun pintaskTypography(): Typography {
    val hanken = HankenGrotesk
    val inter = Inter
    val mono = JetBrainsMono
    return remember(hanken, inter, mono) {
        Typography(
            displayLarge = TextStyle(
                fontFamily = hanken,
                fontWeight = FontWeight.Normal,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                letterSpacing = (-0.25).sp
            ),
            headlineLarge = TextStyle(
                fontFamily = hanken,
                fontWeight = FontWeight.Normal,
                fontSize = 32.sp,
                lineHeight = 40.sp
            ),
            headlineMedium = TextStyle(
                fontFamily = hanken,
                fontWeight = FontWeight.Normal,
                fontSize = 28.sp,
                lineHeight = 36.sp
            ),
            titleLarge = TextStyle(
                fontFamily = hanken,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                lineHeight = 28.sp
            ),
            titleMedium = TextStyle(
                fontFamily = hanken,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = inter,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.5.sp
            ),
            bodyMedium = TextStyle(
                fontFamily = inter,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp
            ),
            bodySmall = TextStyle(
                fontFamily = inter,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp
            ),
            labelMedium = TextStyle(
                fontFamily = mono,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp
            ),
            labelSmall = TextStyle(
                fontFamily = mono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.5.sp
            )
        )
    }
}
