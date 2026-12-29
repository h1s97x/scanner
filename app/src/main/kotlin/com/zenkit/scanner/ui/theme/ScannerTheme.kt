package com.zenkit.scanner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitColors
import com.zenkit.common.designsystem.ZenKitTheme

/**
 * 扫一扫调色板：以 ZenKit 共享色为基底，补齐 v2 语义层次
 * （暖色背景晕染、强调文字色、渐变端点、危险色前景、轨道与 Snackbar）。
 */
data class ScannerPalette(
    val isDark: Boolean,
    val background: Color,
    /** 页面顶部暖色晕染起点，向下过渡到 [background]。 */
    val backgroundTop: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHigh: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    /** 用作文字 / 图标前景的强调色，浅色下比 [accent] 更深以保证对比度。 */
    val accentText: Color,
    /** 主按钮渐变终止色。 */
    val accentDeep: Color,
    val onAccent: Color,
    val accentSoft: Color,
    /** 柔和强调渐变终止色。 */
    val accentSoftEnd: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDangerSoft: Color,
    val hairline: Color,
    val scrim: Color,
    val track: Color,
    val snackbar: Color,
    val onSnackbar: Color,
    val snackbarAction: Color,
) {
    /** 正文色：比标题略浅，保持层级又不过度抢眼。 */
    val body: Color get() = if (isDark) text.copy(alpha = 0.78f) else text.copy(alpha = 0.72f)
}

fun lightScannerPalette(): ScannerPalette = ScannerPalette(
    isDark = false,
    background = ZenKitColors.LightBackground,
    backgroundTop = Color(0xFFFFEFE0),
    surface = ZenKitColors.LightSurface,
    surfaceAlt = Color(0xFFF0F1F3),
    surfaceHigh = Color(0xFFFFFFFF),
    text = ZenKitColors.LightText,
    muted = Color(0xFF6B6E76),
    accent = ZenKitColors.Accent,
    accentText = Color(0xFFC2410C),
    accentDeep = Color(0xFFF0620A),
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E1),
    accentSoftEnd = Color(0xFFFFE3C8),
    onAccentSoft = Color(0xFFA44E00),
    danger = Color(0xFFD9483F),
    dangerSoft = Color(0xFFFFECEA),
    onDangerSoft = Color(0xFFB3261E),
    hairline = Color(0x12000000),
    scrim = Color(0x66000000),
    track = Color(0xFFEBEDF0),
    snackbar = Color(0xFF26282B),
    onSnackbar = Color(0xFFFFFFFF),
    snackbarAction = Color(0xFFFF9A45),
)

fun darkScannerPalette(): ScannerPalette = ScannerPalette(
    isDark = true,
    background = ZenKitColors.DarkBackground,
    backgroundTop = Color(0xFF221910),
    surface = ZenKitColors.DarkSurface,
    surfaceAlt = Color(0xFF343438),
    surfaceHigh = Color(0xFF313135),
    text = ZenKitColors.DarkText,
    muted = ZenKitColors.DarkMuted,
    accent = ZenKitColors.DarkAccent,
    accentText = Color(0xFFFF9A45),
    accentDeep = Color(0xFFFF7A1F),
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3D2A1B),
    accentSoftEnd = Color(0xFF2C1C0F),
    onAccentSoft = Color(0xFFFFB26B),
    danger = Color(0xFFFF6B61),
    dangerSoft = Color(0xFF3D2523),
    onDangerSoft = Color(0xFFFFA199),
    hairline = Color(0x1AFFFFFF),
    scrim = Color(0x99000000),
    track = Color(0xFF2B2D32),
    snackbar = Color(0xFFE9EAEC),
    onSnackbar = Color(0xFF17181A),
    snackbarAction = Color(0xFFB83C0C),
)

val LocalScannerPalette = staticCompositionLocalOf { lightScannerPalette() }

private fun ScannerPalette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = onAccentSoft,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentSoft,
        onSecondaryContainer = onAccentSoft,
        tertiary = accentDeep,
        onTertiary = onAccent,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceAlt,
        onSurfaceVariant = muted,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        outline = muted.copy(alpha = 0.6f),
        outlineVariant = hairline,
        error = danger,
        onError = Color.White,
        errorContainer = dangerSoft,
        onErrorContainer = onDangerSoft,
    )
}

/** 与首批 ZenKit v2 页面一致的圆角体系。 */
object ScannerShapes {
    val Pill = RoundedCornerShape(50)
    val Panel = RoundedCornerShape(28.dp)
    val Card = RoundedCornerShape(24.dp)
    val Control = RoundedCornerShape(18.dp)
    val Badge = RoundedCornerShape(15.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Row = RoundedCornerShape(20.dp)
    val Tile = RoundedCornerShape(14.dp)
    val Snackbar = RoundedCornerShape(18.dp)
    val ViewFinder = RoundedCornerShape(24.dp)
}

private val ScannerTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

/** 扫一扫主题：结果页与权限页跟随系统深浅色；取景页内部固定使用深色相机底色。 */
@Composable
fun ScannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkScannerPalette() else lightScannerPalette()
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = ScannerTypography,
        ) {
            CompositionLocalProvider(
                LocalScannerPalette provides palette,
                content = content,
            )
        }
    }
}
