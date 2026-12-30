package com.vutheanh.gameemuandroid.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vutheanh.gameemuandroid.R

private val AppFontFamily = FontFamily(
    Font(R.font.inter_regular),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)

private val arcade = FontFamily(Font(R.font.jersey_ten))

internal val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = AppFontFamily),
        displayMedium = displayMedium.copy(fontFamily = AppFontFamily),
        displaySmall = displaySmall.copy(fontFamily = AppFontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = AppFontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
        headlineSmall = headlineSmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
        bodyLarge = bodyLarge.copy(fontFamily = AppFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = AppFontFamily),
        bodySmall = bodySmall.copy(fontFamily = AppFontFamily),
        labelLarge = labelLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = AppFontFamily),
        labelSmall = labelSmall.copy(fontFamily = AppFontFamily)
    )
}

// Jersey 10 lacks Vietnamese tone marks. Keep the entire label in Inter in that case.
internal object GameType {
    val console = AppTypography.titleMedium.copy(fontFamily = arcade, fontSize = 21.sp, fontWeight = FontWeight.Normal)
    fun tab(label: String) = if (label.all { it.code < 128 }) console.copy(fontSize = 17.sp, lineHeight = 19.sp)
        else AppTypography.labelMedium
    fun action(label: String) = if (label.all { it.code < 128 }) console.copy(fontSize = 24.sp)
        else AppTypography.titleMedium
}
