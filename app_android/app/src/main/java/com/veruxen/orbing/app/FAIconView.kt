package com.veruxen.orbing.app

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView

/**
 * FontAwesome グリフを表示する TextView.
 * `app:faIcon="bars"` でアイコン名を指定し, `app:faStyle` で solid/regular/brands を選ぶ.
 */
class FAIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatTextView(context, attrs, defStyleAttr) {

    init {
        gravity = Gravity.CENTER
        attrs?.let {
            val a = context.obtainStyledAttributes(it, R.styleable.FAIconView)
            val style = when (a.getInt(R.styleable.FAIconView_faStyle, 0)) {
                1 -> FaIcons.Style.REGULAR
                2 -> FaIcons.Style.BRANDS
                else -> FaIcons.Style.SOLID
            }
            typeface = FaIcons.typeface(context, style)
            a.getString(R.styleable.FAIconView_faIcon)?.let { name -> setIcon(name) }
            a.recycle()
        } ?: run { typeface = FaIcons.typeface(context) }
    }

    fun setIcon(name: String) {
        text = FaIcons.char(name)
    }
}
