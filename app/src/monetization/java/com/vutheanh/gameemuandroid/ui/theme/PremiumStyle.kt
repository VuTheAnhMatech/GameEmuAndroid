package com.vutheanh.gameemuandroid.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vutheanh.gameemuandroid.R

internal object PremiumStyle {
    val background = Color(0xFF14100D)
    val highlight = Color(0xFFFFCA2B)
    val shine = Color(0xFFFFF831)
    val planTint = Color(0xFFFFAC1C).copy(.08f)
    private val headline = FontFamily(Font(R.font.quantix_extrabold))
    private val copy = FontFamily(Font(R.font.quantix_regular))
    private val pixel = FontFamily(Font(R.font.jersey_ten))

    // Keep unsupported diacritics and localized currency strings in Inter.
    private fun String.ascii() = all { it.code < 128 }
    fun title(text: String) = if (text.ascii())
        TextStyle(fontFamily = headline, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-.36).sp)
    else AppTypography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp)

    fun benefit(text: String) = if (text.ascii())
        TextStyle(fontFamily = copy, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-.5).sp)
    else AppTypography.bodyLarge.copy(fontSize = 15.sp)

    fun label(text: String, size: Int = 24) = if (text.ascii())
        TextStyle(fontFamily = pixel, fontSize = size.sp, lineHeight = (size + 2).sp)
    else AppTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = (size * .72f).sp)

    fun color(value: String?): Color? {
        val hex = value?.trim()?.removePrefix("#")?.removePrefix("0x") ?: return null
        if (hex.length != 6 || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        return hex.toLongOrNull(16)?.let { Color(0xFF000000L or it) }
    }
}
