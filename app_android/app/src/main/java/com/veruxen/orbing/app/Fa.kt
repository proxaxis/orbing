package com.veruxen.orbing.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val FaSolid = FontFamily(Font(R.font.fa_solid_900, FontWeight.Black))
private val FaRegular = FontFamily(Font(R.font.fa_regular_400))
private val FaBrands = FontFamily(Font(R.font.fa_brands_400))

fun faFamily(style: FaIcons.Style): FontFamily = when (style) {
    FaIcons.Style.SOLID -> FaSolid
    FaIcons.Style.REGULAR -> FaRegular
    FaIcons.Style.BRANDS -> FaBrands
}

/** FontAwesome グリフを表示する Text. 旧 FAIconView の Compose 版. */
@Composable
fun Fa(
    name: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color = orb.text,
    style: FaIcons.Style = FaIcons.Style.SOLID,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Text(
        text = FaIcons.char(name),
        modifier = modifier,
        color = color,
        fontSize = size,
        lineHeight = lineHeight,
        fontFamily = faFamily(style),
        textAlign = TextAlign.Center,
    )
}

/** 44dp 四方の枠なしアイコンボタン (ツールバー/ヘッダー用) */
@Composable
fun FaButton(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    boxSize: Dp = 44.dp,
    size: TextUnit = 18.sp,
    color: Color = orb.text,
    style: FaIcons.Style = FaIcons.Style.SOLID,
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Fa(name, size = size, color = color, style = style)
    }
}
