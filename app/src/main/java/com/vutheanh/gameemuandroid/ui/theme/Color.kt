package com.vutheanh.gameemuandroid.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Màu M3 của app: thay bằng bản export Kotlin từ Material Theme Builder (material-foundation.github.io/material-theme-builder).
// Đổi background thì sửa cả window_background trong res/values*/colors.xml.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF4355B9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEE0FF),
    onPrimaryContainer = Color(0xFF00105C),
    inversePrimary = Color(0xFFBAC3FF),
    secondary = Color(0xFF5B5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E1F9),
    onSecondaryContainer = Color(0xFF191A2C),
    tertiary = Color(0xFF006A6A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC4ECEA),
    onTertiaryContainer = Color(0xFF00201F),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    surfaceTint = Color(0xFF4355B9),
    inverseSurface = Color(0xFF303036),
    inverseOnSurface = Color(0xFFF2EFF7),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFC6C5D0),
    surfaceDim = Color(0xFFDBD9E0),
    surfaceBright = Color(0xFFFBF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFE9E7EF),
    surfaceContainerHighest = Color(0xFFE4E1E9)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFBAC3FF),
    onPrimary = Color(0xFF08218A),
    primaryContainer = Color(0xFF293CA0),
    onPrimaryContainer = Color(0xFFDEE0FF),
    inversePrimary = Color(0xFF4355B9),
    secondary = Color(0xFFC4C5DD),
    onSecondary = Color(0xFF2D2F42),
    secondaryContainer = Color(0xFF444559),
    onSecondaryContainer = Color(0xFFE0E1F9),
    tertiary = Color(0xFF4CDADA),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF004F50),
    onTertiaryContainer = Color(0xFF6FF7F6),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = Color(0xFFC6C5D0),
    surfaceTint = Color(0xFFBAC3FF),
    inverseSurface = Color(0xFFE4E1E9),
    inverseOnSurface = Color(0xFF303036),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF46464F),
    surfaceDim = Color(0xFF121318),
    surfaceBright = Color(0xFF38393F),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25),
    surfaceContainerHigh = Color(0xFF29292F),
    surfaceContainerHighest = Color(0xFF34343A)
)

/** Màu ngữ nghĩa ngoài bảng màu M3, gọi qua `AppTheme.colors`. Thêm màu mới: thêm field và giá trị cho cả 2 bộ bên dưới. */
@Immutable
internal data class AppColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color
)

internal val LightAppColors = AppColors(
    success = Color(0xFF386A20),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFB8F397),
    onSuccessContainer = Color(0xFF042100),
    warning = Color(0xFF7C5800),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFFDEA6),
    onWarningContainer = Color(0xFF271900),
    info = Color(0xFF00639B),
    onInfo = Color(0xFFFFFFFF),
    infoContainer = Color(0xFFCEE5FF),
    onInfoContainer = Color(0xFF001D33)
)

internal val DarkAppColors = AppColors(
    success = Color(0xFF9DD67D),
    onSuccess = Color(0xFF0C3900),
    successContainer = Color(0xFF205107),
    onSuccessContainer = Color(0xFFB8F397),
    warning = Color(0xFFF8BD2A),
    onWarning = Color(0xFF412D00),
    warningContainer = Color(0xFF5E4200),
    onWarningContainer = Color(0xFFFFDEA6),
    info = Color(0xFF96CCFF),
    onInfo = Color(0xFF003353),
    infoContainer = Color(0xFF004A76),
    onInfoContainer = Color(0xFFCEE5FF)
)

internal object PlayerColors {
    val background = Color(0xFF101421)
    val foreground = Color.White
    val hint = Color(0xFFBAC6DD)
    val pressed = Color(0xFF198772)
    val action = Color(0xFF6449BF)
    val pad = Color(0xFF303950)
}

// GameEmu surfaces use a fixed dark palette so artwork and controls keep their contrast.
internal val LibraryColors = DarkColors.copy(
    primary = Color(0xFFFFCB25),
    onPrimary = Color(0xFF251C00),
    primaryContainer = Color(0xFF544020),
    onPrimaryContainer = Color(0xFFFFE6A4),
    secondaryContainer = Color(0xFF443A23),
    onSecondaryContainer = Color(0xFFFFD968),
    tertiaryContainer = Color(0xFF604218),
    surfaceTint = Color(0xFFFFCB25),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFFAF9FC),
    onSurfaceVariant = Color(0xFFC1C1CA),
    outlineVariant = Color(0xFF414147),
    surfaceContainer = Color(0xFF212228),
    surfaceContainerHigh = Color(0xFF2B2C32)
)

internal object GamePalette {
    val warm = Color(0xFF221801)
    val canvas = Color(0xFF11100E)
    val sheet = Color(0xFF17181C)
    val glass = Color.White.copy(alpha = .065f)
    val edge = Color.White.copy(alpha = .16f)
    val divider = Color.White.copy(alpha = .075f)
    val ink = Color(0xFF442508)
    val amber = Color(0xFFFFA71C)
    val light = Color(0xFFFFF2A8)
    val card = Color(0xFF161514)
    val glows = listOf(Color(0xFFFFCF5F), Color(0xC7018DFF), Color(0xC7FF5F97))
}
