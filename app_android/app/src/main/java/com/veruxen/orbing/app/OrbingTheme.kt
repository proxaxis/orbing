package com.veruxen.orbing.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * セマンティック色セット. 値は values/colors.xml (+ values-night) が正本で,
 * colorResource 経由なのでライト/ダークはリソース解決に任せる.
 */
data class OrbingColors(
    val bg: Color,
    val panel: Color,
    val divider: Color,
    val text: Color,
    val textLight: Color,
    val textOnPrimary: Color,
    val selBg: Color,
    val todayCell: Color,
    val overlay: Color,
    val sunday: Color,
    val saturday: Color,
    val primary: Color,
    val primaryDark: Color,
    val todayNum: Color,
    val accentBlue: Color,
)

val LocalOrbingColors = staticCompositionLocalOf<OrbingColors> {
    error("OrbingTheme 外で orb を参照した")
}

val orb: OrbingColors
    @Composable get() = LocalOrbingColors.current

/** ライトパレット — values/colors.xml と同じ値を持つ (個人設定で明示切替できるよう Kotlin 側にも定義) */
private val LightPalette = OrbingColors(
    bg = Color(0xFFFFFFFF),
    panel = Color(0xFFF1F2F4),
    divider = Color(0xFFE2E4E8),
    text = Color(0xFF1B1B1B),
    textLight = Color(0xFF8A8F98),
    textOnPrimary = Color(0xFFFFFFFF),
    selBg = Color(0xFFFAD4D4),
    todayCell = Color(0xFFDCEDC8),
    overlay = Color(0xB3FFFFFF),
    sunday = Color(0xFFD64541),
    saturday = Color(0xFF3B6BD6),
    primary = Color(0xFFEF5350),
    primaryDark = Color(0xFFD64541),
    todayNum = Color(0xFF3FA45B),
    accentBlue = Color(0xFF5B8DEF),
)

/** ダークパレット — values-night/colors.xml と同じ値 */
private val DarkPalette = OrbingColors(
    bg = Color(0xFF1A1A1A),
    panel = Color(0xFF333333),
    divider = Color(0xFF4D4D4D),
    text = Color(0xFFFFFFFF),
    textLight = Color(0xFF666666),
    textOnPrimary = Color(0xFFFFFFFF),
    selBg = Color(0xFF4A3030),
    todayCell = Color(0xFF2E4030),
    overlay = Color(0xB3000000),
    sunday = Color(0xFFD64541),
    saturday = Color(0xFF3B6BD6),
    primary = Color(0xFFEF5350),
    primaryDark = Color(0xFFD64541),
    todayNum = Color(0xFF3FA45B),
    accentBlue = Color(0xFF5B8DEF),
)

/** 個人設定のテーマを解決してダーク表示にするか */
@Composable
fun isOrbingDark(theme: String): Boolean = when (theme) {
    "LIGHT" -> false
    "DARK" -> true
    else -> isSystemInDarkTheme()
}

/** テーマ名を解決したパレット (OrbingTheme 外でも色が必要な場合用) */
@Composable
fun orbingPalette(theme: String): OrbingColors = if (isOrbingDark(theme)) DarkPalette else LightPalette

@Composable
fun OrbingTheme(theme: String = "SYSTEM", content: @Composable () -> Unit) {
    val dark = isOrbingDark(theme)
    val colors = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.textOnPrimary,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.bg,
            onSurface = colors.text,
            surfaceVariant = colors.panel,
            onSurfaceVariant = colors.textLight,
            outline = colors.divider,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.textOnPrimary,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.bg,
            onSurface = colors.text,
            surfaceVariant = colors.panel,
            onSurfaceVariant = colors.textLight,
            outline = colors.divider,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalOrbingColors provides colors, content = content)
    }
}

// ---- 旧 drawable 相当の背景ヘルパー ----

/** bg_field: panel 塗り + 角丸8dp */
@Composable
fun Modifier.fieldBg(radius: Dp = 8.dp) = background(orb.panel, RoundedCornerShape(radius))

/** bg_field_border: panel 塗り + divider 1dp 枠 + 角丸8dp */
@Composable
fun Modifier.fieldBorder(radius: Dp = 8.dp) =
    background(orb.panel, RoundedCornerShape(radius))
        .border(1.dp, orb.divider, RoundedCornerShape(radius))

/** bg_card: panel 塗り + 角丸10dp */
@Composable
fun Modifier.cardBg(radius: Dp = 10.dp) = background(orb.panel, RoundedCornerShape(radius))

/** bg_card_white: bg 塗り + divider 枠 + 角丸10dp */
@Composable
fun Modifier.cardWhite(radius: Dp = 10.dp) =
    background(orb.bg, RoundedCornerShape(radius))
        .border(1.dp, orb.divider, RoundedCornerShape(radius))

/** bg_button_primary: primary 塗り + 角丸8dp */
@Composable
fun Modifier.primaryBg(radius: Dp = 8.dp) = background(orb.primary, RoundedCornerShape(radius))

/** bg_fab / bg_badge: primary の円 */
@Composable
fun Modifier.primaryCircle() = background(orb.primary, CircleShape)

/** bg_swatch_ring: bg 塗り + primary 2dp 円枠 */
@Composable
fun Modifier.swatchRing() =
    background(orb.bg, CircleShape).border(2.dp, orb.primary, CircleShape)

/** bg_sel_cell: sel_bg 塗り + primary 1dp 枠 */
@Composable
fun Modifier.selCellBg() =
    background(orb.selBg).border(1.dp, orb.primary)

/** 丸い色ドット (カレンダー色など) */
@Composable
fun Modifier.colorDot(size: Dp, color: Color, strokeDivider: Boolean = false): Modifier =
    size(size)
        .clip(CircleShape)
        .background(color)
        .then(if (strokeDivider) Modifier.border(1.dp, orb.divider, CircleShape) else Modifier)
