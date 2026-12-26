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

@Composable
fun OrbingTheme(content: @Composable () -> Unit) {
    val colors = OrbingColors(
        bg = colorResource(R.color.bg),
        panel = colorResource(R.color.panel),
        divider = colorResource(R.color.divider),
        text = colorResource(R.color.text),
        textLight = colorResource(R.color.text_light),
        textOnPrimary = colorResource(R.color.text_on_primary),
        selBg = colorResource(R.color.sel_bg),
        todayCell = colorResource(R.color.today_cell),
        overlay = colorResource(R.color.overlay),
        sunday = colorResource(R.color.sunday),
        saturday = colorResource(R.color.saturday),
        primary = colorResource(R.color.primary),
        primaryDark = colorResource(R.color.primary_dark),
        todayNum = Color(0xFF3FA45B),
        accentBlue = Color(0xFF5B8DEF),
    )
    val scheme = if (isSystemInDarkTheme()) {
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
