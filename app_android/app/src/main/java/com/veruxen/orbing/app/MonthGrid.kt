package com.veruxen.orbing.app

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout

/**
 * 7列xN週のセルグリッド.
 * タップは各セルに流し, スロップを超えたドラッグは横取りして
 * 日付範囲選択 (start→end のセル位置) としてコールバックする.
 */
class MonthGrid @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    /** ローカル座標 -> セル位置 (週, 列). 範囲外は null */
    var cellResolver: ((x: Float, y: Float) -> Pair<Int, Int>?)? = null
    /** ドラッグ中の範囲更新通知 */
    var onRangeUpdate: ((start: Pair<Int, Int>, end: Pair<Int, Int>) -> Unit)? = null
    /** 指を離した時点の範囲確定通知 (x, y = 離した画面座標) */
    var onRangeSelect: ((start: Pair<Int, Int>, end: Pair<Int, Int>, x: Float, y: Float) -> Unit)? = null
    /** 水平スワイプ確定時の月移動通知 (dir: +1=次月, -1=前月) */
    var onSwipe: ((dir: Int) -> Unit)? = null
    /** 範囲ドラッグが水平スワイプに切り替わったときのハイライト解除通知 */
    var onRangeCancel: (() -> Unit)? = null

    private var downPos: Pair<Int, Int>? = null
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var horizontal = false
    private var cancelSent = false
    private var lpFired = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val lpHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val lpRunnable = Runnable {
        lpFired = true
        // 長押し成立後のドラッグは ScrollView に横取りさせない
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    /** 水平方向が優位かつ幅の3割を超えたら月移動スワイプとみなす */
    private fun isHorizontalSwipe(ev: MotionEvent): Boolean {
        val dx = ev.x - downX
        val dy = ev.y - downY
        return kotlin.math.abs(dx) > width * 0.30f && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 2f
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                downPos = cellResolver?.invoke(ev.x, ev.y)
                dragging = false
                horizontal = false
                cancelSent = false
                lpFired = false
                lpHandler.postDelayed(lpRunnable, 500)
            }
            MotionEvent.ACTION_MOVE -> {
                if (downPos != null && !dragging) {
                    val dx = kotlin.math.abs(ev.x - downX)
                    val dy = kotlin.math.abs(ev.y - downY)
                    // 長押し成立後は全方向を範囲選択として横取り.
                    // 未成立なら横優位の移動のみ横取りし, 縦ドラッグは ScrollView のスクロールに任せる
                    val want = if (lpFired) dx > slop || dy > slop else dx > slop && dx > dy
                    if (want) {
                        dragging = true
                        lpHandler.removeCallbacks(lpRunnable)
                        return true
                    }
                }
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val down = downPos ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                // 長押し成立後は常に範囲選択モード, 未成立なら水平スワイプのみ検出
                if (!lpFired && !horizontal && isHorizontalSwipe(ev)) {
                    horizontal = true
                    if (!cancelSent) {
                        cancelSent = true
                        onRangeCancel?.invoke()
                    }
                }
                if (lpFired) {
                    cellResolver?.invoke(ev.x, ev.y)?.let { onRangeUpdate?.invoke(down, it) }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (horizontal || (!lpFired && isHorizontalSwipe(ev))) {
                    val dx = ev.x - downX
                    onSwipe?.invoke(if (dx < 0) 1 else -1)
                } else if (lpFired) {
                    // 長押しからのドラッグのみ範囲確定 (即ドラッグは何もしない)
                    val end = cellResolver?.invoke(ev.x, ev.y) ?: down
                    onRangeSelect?.invoke(down, end, ev.rawX, ev.rawY)
                }
                lpHandler.removeCallbacks(lpRunnable)
                dragging = false
                horizontal = false
                cancelSent = false
                lpFired = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                lpHandler.removeCallbacks(lpRunnable)
                dragging = false
                horizontal = false
                cancelSent = false
                lpFired = false
                return true
            }
        }
        return false
    }
}
