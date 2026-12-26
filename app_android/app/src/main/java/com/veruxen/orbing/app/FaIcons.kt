package com.veruxen.orbing.app

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat

/**
 * FontAwesome Free 6.7.2 のグリフマップ.
 * フォントは res/font 配下の OTF を使い, アイコン名から Private Use Area の文字を返す.
 */
object FaIcons {

    private var solid: Typeface? = null
    private var regular: Typeface? = null
    private var brands: Typeface? = null

    fun typeface(context: Context, style: Style = Style.SOLID): Typeface = when (style) {
        Style.SOLID -> solid ?: ResourcesCompat.getFont(context, R.font.fa_solid_900)!!.also { solid = it }
        Style.REGULAR -> regular ?: ResourcesCompat.getFont(context, R.font.fa_regular_400)!!.also { regular = it }
        Style.BRANDS -> brands ?: ResourcesCompat.getFont(context, R.font.fa_brands_400)!!.also { brands = it }
    }

    enum class Style { SOLID, REGULAR, BRANDS }

    /** アイコン名から表示用文字列を返す. 未知の名前は question を返す. */
    fun char(name: String): String = MAP[name]?.toString() ?: "\uf128"

    val MAP: Map<String, Char> = mapOf(
        "align-left" to '',
        "alarm-clock" to '',
        "angles-down" to '',
        "angles-up" to '',
        "arrow-left" to '',
        "arrow-right" to '',
        "arrow-down" to '',
        "arrow-up" to '',
        "arrow-right-from-bracket" to '',
        "arrows-rotate" to '',
        "arrows-up-down" to '',
        "bars" to '',
        "bars-staggered" to '',
        "bell" to '',
        "cake-candles" to '',
        "calendar" to '',
        "calendar-check" to '',
        "calendar-day" to '',
        "calendar-days" to '',
        "calendar-plus" to '',
        "check" to '',
        "chevron-down" to '',
        "chevron-right" to '',
        "chevron-up" to '',
        "circle" to '',
        "circle-check" to '',
        "circle-info" to '',
        "clipboard" to '',
        "clock" to '',
        "cloud" to '',
        "cloud-arrow-down" to '',
        "cloud-bolt" to '',
        "cloud-rain" to '',
        "cloud-showers-heavy" to '',
        "cloud-sun" to '',
        "comment" to '',
        "copy" to '',
        "crown" to '',
        "database" to '',
        "door-open" to '',
        "ellipsis-vertical" to '',
        "envelope" to '',
        "eye" to '',
        "eye-slash" to '',
        "file" to '',
        "file-circle-plus" to '',
        "file-pen" to '',
        "file-shield" to '',
        "filter" to '',
        "floppy-disk" to '',
        "gear" to '',
        "globe" to '',
        "google" to '',
        "house" to '',
        "image" to '',
        "layer-group" to '',
        "link" to '',
        "list-check" to '',
        "location-arrow" to '',
        "location-dot" to '',
        "magnifying-glass" to '',
        "microsoft" to '',
        "minus" to '',
        "note-sticky" to '',
        "palette" to '',
        "pencil" to '',
        "plus" to '',
        "smog" to '',
        "snowflake" to '',
        "sun" to '',
        "robot" to '',
        "rotate" to '',
        "rotate-left" to '',
        "share-nodes" to '',
        "shield-halved" to '',
        "sliders" to '',
        "square" to '',
        "square-check" to '',
        "square-plus" to '',
        "star" to '',
        "tag" to '',
        "thumbtack" to '',
        "trash" to '',
        "user" to '',
        "user-group" to '',
        "user-lock" to '',
        "user-plus" to '',
        "users" to '',
        "wand-magic-sparkles" to '',
        "xmark" to '',
    )
}
