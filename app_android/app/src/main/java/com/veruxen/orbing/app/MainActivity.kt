package com.veruxen.orbing.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.setMargins
import androidx.core.view.setPadding
import com.veruxen.orbing.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private enum class Mode { MONTH, VERTICAL, WEEK }
    private var mode = Mode.MONTH
    private var paneOpen = false
    private var quickOpen = false
    /** 選択中の日付範囲 (グリッドの平坦化インデックス wi*7+col) */
    private var selRangeIdx: IntRange? = null
    private var calListOpen = true
    private var sessionOpen = false
    /** 表示中の年月とその週セル列 */
    private var curYear = 2026
    private var curMonth = 12
    private val weeks get() = MockData.weeksOf(curYear, curMonth)
    private var cellViews = mutableMapOf<Pair<Int, Int>, View>()
    private var cellDownTime = 0L
    private var cellLongPressed = false
    private val cellLpHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val cellLpRunnable = Runnable { cellLongPressed = true }

    private val dp get() = resources.displayMetrics.density
    private fun Int.dp() = (this * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.navButton.setOnClickListener {
            binding.drawerLayout.openDrawer(GravityCompat.START)
        }
        binding.menuButton.setOnClickListener { showViewMenu() }
        binding.paneClose.setOnClickListener { closePane() }
        binding.fab.setOnClickListener { openQuickPane() }
        binding.quickClose.setOnClickListener { closeQuickPane() }
        binding.menuOverlay.setOnClickListener { hideMenu() }
        binding.menuPanel.setOnClickListener { /* swallow */ }
        binding.calListMenu.setOnClickListener { showCalListMenu() }
        binding.sessionMenu.setOnClickListener { showSessionMenu() }
        binding.calListHeader.setOnClickListener {
            calListOpen = !calListOpen
            binding.calListRows.visibility = if (calListOpen) View.VISIBLE else View.GONE
            binding.calListChevron.setIcon(if (calListOpen) "chevron-up" else "chevron-right")
        }
        binding.sessionHeader.setOnClickListener {
            sessionOpen = !sessionOpen
            binding.sessionBody.visibility = if (sessionOpen) View.VISIBLE else View.GONE
            binding.sessionChevron.setIcon(if (sessionOpen) "chevron-up" else "chevron-right")
        }

        setupPaneDrag()

        buildNavPane()
        render()
        updateFabMargin()
    }

    // ---------- 日付ペインのドラッグ拡縮 ----------

    private var paneDragStartY = 0f
    private var paneDragStartHeight = 0

    private val collapsedH get() = 84.dp()
    private val minH get() = 160.dp()

    private var paneMoved = false
    private val paneLongPress = Runnable { showDayContextMenu() }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun setupPaneDrag() {
        attachPaneDrag(binding.datePane, binding.paneHandle, binding.paneTitle,
            binding.paneScroll, paneLongPress)
        attachPaneDrag(binding.quickPane, binding.quickHandle, binding.quickTitle,
            binding.quickBody, null)
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun attachPaneDrag(
        pane: View, handle: View, title: View, body: View,
        longPress: Runnable?,
    ) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val listener = View.OnTouchListener { _, ev ->
            val maxH = ((binding.root.height) * 0.85f).toInt()
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    paneDragStartY = ev.rawY
                    paneDragStartHeight = pane.height
                    paneMoved = false
                    // 長押し = 選択日のコンテキストメニュー (セル側は範囲選択専用)
                    longPress?.let { handler.postDelayed(it, 550) }
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    if (kotlin.math.abs(ev.rawY - paneDragStartY) > 8) {
                        paneMoved = true
                        longPress?.let { handler.removeCallbacks(it) }
                    }
                    val h = (paneDragStartHeight + (paneDragStartY - ev.rawY))
                        .toInt().coerceIn(collapsedH, maxH)
                    pane.layoutParams =
                        pane.layoutParams.apply { height = h }
                    body.visibility =
                        if (h < minH) View.GONE else View.VISIBLE
                    updateFabMargin()
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    longPress?.let { handler.removeCallbacks(it) }
                    if (!paneMoved && ev.eventTime - ev.downTime < 500) {
                        // タップ: 半分未満なら画面の半分まで開く, 半分以上なら既定に戻す
                        val half = (binding.root.height * 0.5f).toInt()
                        val target = if (pane.height < half) half else 220.dp()
                        pane.layoutParams =
                            pane.layoutParams.apply { height = target }
                        body.visibility = View.VISIBLE
                        updateFabMargin()
                    } else if (pane.height < 150.dp()) {
                        // 150dp 未満まで縮めたらタイトルバーだけの最小化状態へ
                        pane.layoutParams =
                            pane.layoutParams.apply { height = collapsedH }
                        body.visibility = View.GONE
                        updateFabMargin()
                    }
                    true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    longPress?.let { handler.removeCallbacks(it) }
                    true
                }
                else -> false
            }
        }
        handle.setOnTouchListener(listener)
        title.setOnTouchListener(listener)
    }

    /** FAB を日付ペインの直上に追従させ, ビュー領域の下端もペイン分だけ押し上げる */
    private fun updateFabMargin() {
        val paneH = when {
            quickOpen -> binding.quickPane.layoutParams.height
            paneOpen -> binding.datePane.layoutParams.height
            else -> 0
        }
        val lp = binding.fab.layoutParams as FrameLayout.LayoutParams
        lp.bottomMargin = paneH + if (paneH > 0) 12.dp() else 16.dp()
        binding.fab.layoutParams = lp
        // ペイン展開時はカレンダーの可視領域をペイン上端までに制限し, グリッドをスクロール可能にする
        binding.viewContainer.setPadding(0, 0, 0, paneH)
    }

    // ---------- 自然言語登録ペイン ----------

    private fun openQuickPane() {
        quickOpen = true
        binding.datePane.visibility = View.GONE
        binding.quickPane.visibility = View.VISIBLE
        if (binding.quickPane.height < minH) {
            binding.quickPane.layoutParams =
                binding.quickPane.layoutParams.apply { height = 200.dp() }
        }
        binding.quickBody.visibility = View.VISIBLE
        updateFabMargin()
        binding.quickInput.post {
            binding.quickInput.requestFocus()
            val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            imm?.showSoftInput(binding.quickInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun closeQuickPane() {
        val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(binding.quickInput.windowToken, 0)
        quickOpen = false
        binding.quickPane.visibility = View.GONE
        // 閉じたら予定一覧 (日付ペイン) に戻る — 選択日, なければ今日を表示
        val range = selRangeIdx ?: todayIdx().let { it..it }
        selRangeIdx = range
        render()
        openPane(range.first, range.last)
    }

    private fun todayIdx(): Int {
        weeks.forEachIndexed { wi, week ->
            week.forEachIndexed { col, day -> if (day.today) return wi * 7 + col }
        }
        return 0
    }

    // ---------- ビュー切替 ----------

    private fun render() {
        when (mode) {
            Mode.MONTH, Mode.VERTICAL -> {
                binding.toolbarTitle.text = "${curMonth}月"
                binding.toolbarYear.text = "${curYear}年"
                binding.toolbarYear.visibility = View.VISIBLE
            }
            Mode.WEEK -> {
                binding.toolbarTitle.text = "12/21 - 12/27"
                binding.toolbarYear.visibility = View.GONE
            }
        }
        val inflater = LayoutInflater.from(this)
        binding.viewContainer.removeAllViews()
        cellViews.clear()
        when (mode) {
            Mode.MONTH -> {
                val v = inflater.inflate(R.layout.view_month, binding.viewContainer, false)
                binding.viewContainer.addView(v)
                val grid = v.findViewById<MonthGrid>(R.id.monthGrid)
                buildMonth(grid, weeks)
                setupRangeSelect(grid)
            }
            Mode.VERTICAL -> {
                val v = inflater.inflate(R.layout.view_vertical, binding.viewContainer, false)
                binding.viewContainer.addView(v)
                val grid = v.findViewById<LinearLayout>(R.id.verticalGrid)
                repeat(3) { i ->
                    var y = curYear
                    var m = curMonth + i
                    if (m > 12) { y += (m - 1) / 12; m = (m - 1) % 12 + 1 }
                    val label = TextView(this).apply {
                        text = "${y}年 ${m}月"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(Color.parseColor("#8A8F98"))
                        setPadding(4.dp(), 10.dp(), 0, 4.dp())
                    }
                    grid.addView(label)
                    buildMonth(grid, MockData.weeksOf(y, m), weeksHeight = false, ym = y to m)
                }
            }
            Mode.WEEK -> {
                val v = inflater.inflate(R.layout.view_week, binding.viewContainer, false)
                binding.viewContainer.addView(v)
                buildWeek(v)
            }
        }
    }

    /** 週×7列のセルグリッドを構築する. ym はそのグリッドが表す年月 (月外セルの天気解決に使う) */
    private fun buildMonth(
        grid: LinearLayout,
        weeks: List<List<MockData.Day>>,
        weeksHeight: Boolean = true,
        ym: Pair<Int, Int> = curYear to curMonth,
    ) {
        val inflater = LayoutInflater.from(this)
        if (weeksHeight) {
            // セル高=固定の仕様: 1行は最低 105dp (実アプリの --calendar-cell-min-height 相当).
            // これより小さい領域では縮めずに ScrollView でスクロールする
            grid.minimumHeight = weeks.size * 105.dp()
        }
        for ((wi, week) in weeks.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            if (weeksHeight) {
                row.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
            } else {
                row.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 70.dp()
                )
            }
            for ((col, day) in week.withIndex()) {
                val cell = inflater.inflate(R.layout.cell_day, row, false)
                cellViews[wi to col] = cell
                val selected = selRangeIdx?.contains(wi * 7 + col) == true
                if (day.off) cell.setBackgroundResource(R.drawable.bg_off_cell)
                else if (selected) cell.setBackgroundResource(R.drawable.bg_sel_cell)
                else if (day.today) cell.setBackgroundResource(R.drawable.bg_today_cell)

                val num = cell.findViewById<TextView>(R.id.dayNum)
                num.text = day.num.toString()
                if (day.today && selected && !day.off) {
                    // 今日が選択されたときは日付部分を緑で埋める
                    num.setBackgroundResource(R.drawable.bg_today_num)
                    num.setTextColor(Color.WHITE)
                    num.setPadding(6.dp(), 0, 6.dp(), 0)
                } else if (col == 0) num.setTextColor(Color.parseColor("#D64541"))
                else if (col == 6) num.setTextColor(Color.parseColor("#3B6BD6"))
                else if (day.today) num.setTextColor(Color.parseColor("#3FA45B"))
                if (day.off) num.alpha = 0.4f

                // セル右上の天気アイコン (予報範囲内の日付のみ)
                val (gy, gm) = ym
                val (cy, cm) = when {
                    day.off && wi == 0 -> if (gm == 1) gy - 1 to 12 else gy to gm - 1
                    day.off -> if (gm == 12) gy + 1 to 1 else gy to gm + 1
                    else -> gy to gm
                }
                val weather = MockData.weatherFor(cy, cm, day.num)
                val wv = cell.findViewById<FAIconView>(R.id.dayWeather)
                wv.visibility = if (weather != null) View.VISIBLE else View.GONE
                if (weather != null) wv.setIcon(weather.icon)

                val bars = cell.findViewById<LinearLayout>(R.id.bars)
                for (bar in day.bars) {
                    val tv = TextView(this).apply {
                        text = bar.label
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                        setTextColor(Color.WHITE)
                        setPadding(4.dp(), 1.dp(), 4.dp(), 1.dp())
                        background = GradientDrawable().apply {
                            cornerRadius = 3f * dp
                            setColor(bar.color)
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, 1.dp(), 2.dp(), 0) }
                    }
                    bars.addView(tv)
                }
                cell.setOnClickListener {
                    selRangeIdx = (wi * 7 + col)..(wi * 7 + col)
                    render()
                    openPane(wi * 7 + col, wi * 7 + col)
                }
                // 長押し = メニュー (ただしドラッグ開始で範囲選択に移行するため, 離した時に判定)
                cell.setOnTouchListener { _, ev ->
                    when (ev.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN -> {
                            cellDownTime = ev.eventTime
                            cellLongPressed = false
                            cellLpHandler.postDelayed(cellLpRunnable, 500)
                            false
                        }
                        android.view.MotionEvent.ACTION_UP ->
                            if (cellLongPressed) {
                                cellLpHandler.removeCallbacks(cellLpRunnable)
                                selRangeIdx = (wi * 7 + col)..(wi * 7 + col)
                                render()
                                showDayContextMenu(ev.rawX, ev.rawY)
                                true
                            } else false
                        android.view.MotionEvent.ACTION_CANCEL -> {
                            // グリッドへのドラッグ横取り: 長押し成立後ならフラグを残す
                            cellLpHandler.removeCallbacks(cellLpRunnable)
                            false
                        }
                        else -> false
                    }
                }
                row.addView(cell)
            }
            grid.addView(row)
        }
    }

    private fun buildWeek(root: View) {
        val canvas = root.findViewById<FrameLayout>(R.id.weekCanvas)
        val daysRow = root.findViewById<LinearLayout>(R.id.weekDaysRow)

        // 曜日行: 時計列 60dp + 7列
        val spacer = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(56.dp(), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        daysRow.addView(spacer)
        val names = listOf("日", "月", "火", "水", "木", "金", "土")
        for (i in 0..6) {
            val t = TextView(this).apply {
                text = names[i]
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(if (i == 4) Color.parseColor("#EF5350") else Color.parseColor("#1B1B1B"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            daysRow.addView(t)
        }

        // 時間ラベル + 罫線
        val hourPx = 60.dp()
        for (h in 6..23) {
            val label = TextView(this).apply {
                text = "%d:00".format(h)
                textSize = 10f
                setTextColor(Color.parseColor("#8A8F98"))
                layoutParams = FrameLayout.LayoutParams(48.dp(), 16.dp()).apply {
                    leftMargin = 4.dp(); topMargin = h * hourPx
                }
            }
            val line = View(this).apply {
                setBackgroundColor(Color.parseColor("#E3E7EB"))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, 1
                ).apply { topMargin = h * hourPx + 8.dp() }
            }
            canvas.addView(line)
            canvas.addView(label)
        }

        // イベントブロック
        fun block(dayCol: Int, startMin: Int, endMin: Int, color: Int, label: String) {
            val w = canvas.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val colW = (w - 56.dp()) / 7f
            val tv = TextView(this).apply {
                text = label
                textSize = 9f
                setTextColor(Color.WHITE)
                setPadding(4.dp(), 2.dp(), 4.dp(), 0)
                background = GradientDrawable().apply {
                    cornerRadius = 4f * dp
                    setColor(color)
                }
            }
            val lp = FrameLayout.LayoutParams(colW.toInt() - 4.dp(), ((endMin - startMin) * hourPx / 60f).toInt())
            lp.leftMargin = 56.dp() + (colW * dayCol).toInt() + 2.dp()
            lp.topMargin = (startMin * hourPx / 60f).toInt()
            tv.layoutParams = lp
            canvas.post {
                val w2 = canvas.width
                val colW2 = (w2 - 56.dp()) / 7f
                lp.width = colW2.toInt() - 4.dp()
                lp.leftMargin = 56.dp() + (colW2 * dayCol).toInt() + 2.dp()
                tv.layoutParams = lp
            }
            tv.setOnClickListener { openEventDetail() }
            canvas.addView(tv)
        }

        block(3, 10 * 60, 12 * 60, MockData.PINK, "定例MTG")
        block(4, 13 * 60, 15 * 60, MockData.TEAL, "顧客打合せ")
    }

    // ---------- 範囲選択 ----------

    private fun setupRangeSelect(grid: MonthGrid) {
        val rows = weeks.size
        grid.cellResolver = { x, y ->
            if (grid.height == 0 || grid.width == 0) null
            else {
                val r = (y / (grid.height / rows.toFloat())).toInt().coerceIn(0, rows - 1)
                val c = (x / (grid.width / 7f)).toInt().coerceIn(0, 6)
                r to c
            }
        }
        grid.onRangeUpdate = { s, e -> updateRangeHighlight(s, e) }
        grid.onRangeCancel = { clearHighlight() }
        grid.onSwipe = { dir -> shiftMonth(dir) }
        grid.onRangeSelect = { s, e, x, y ->
            val lo = minOf(s.first * 7 + s.second, e.first * 7 + e.second)
            val hi = maxOf(s.first * 7 + s.second, e.first * 7 + e.second)
            selRangeIdx = lo..hi
            render()
            if (cellLongPressed) {
                // 長押しからのドラッグ → 離した位置にコンテキストメニュー
                cellLongPressed = false
                showDayContextMenu(x, y)
            } else {
                openPane(lo, hi)
            }
        }
    }

    private var lastShiftAt = 0L

    /** グリッドの左右スワイプで月を前後に移動する */
    private fun shiftMonth(dir: Int) {
        // 同一ジェスチャーの二重発火対策
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastShiftAt < 300) return
        lastShiftAt = now
        var m = curMonth + dir
        if (m > 12) { curYear += (m - 1) / 12; m = (m - 1) % 12 + 1 }
        else if (m < 1) { curYear += (m - 12) / 12; m = 12 + (m - 1) % 12 }
        curMonth = m
        selRangeIdx = null
        render()
    }

    private fun updateRangeHighlight(s: Pair<Int, Int>, e: Pair<Int, Int>) {
        val lo = minOf(s.first * 7 + s.second, e.first * 7 + e.second)
        val hi = maxOf(s.first * 7 + s.second, e.first * 7 + e.second)
        cellViews.forEach { (pos, v) ->
            val day = weeks[pos.first][pos.second]
            when {
                day.off -> v.setBackgroundResource(R.drawable.bg_off_cell)
                (pos.first * 7 + pos.second) in lo..hi -> v.setBackgroundResource(R.drawable.bg_sel_cell)
                day.today -> v.setBackgroundResource(R.drawable.bg_today_cell)
                else -> v.background = null
            }
        }
    }

    /** 範囲ドラッグ中のハイライトを解除する (月移動スワイプに移行したとき) */
    private fun clearHighlight() {
        cellViews.forEach { (pos, v) ->
            val day = weeks[pos.first][pos.second]
            when {
                day.off -> v.setBackgroundResource(R.drawable.bg_off_cell)
                selRangeIdx?.contains(pos.first * 7 + pos.second) == true ->
                    v.setBackgroundResource(R.drawable.bg_sel_cell)
                day.today -> v.setBackgroundResource(R.drawable.bg_today_cell)
                else -> v.background = null
            }
        }
    }

    /** 平坦化インデックス -> (Day, 年, 月) */
    private fun dateOf(idx: Int): Triple<MockData.Day, Int, Int> {
        val day = weeks[idx / 7][idx % 7]
        val (py, pm) = if (curMonth == 1) curYear - 1 to 12 else curYear to curMonth - 1
        val (ny, nm) = if (curMonth == 12) curYear + 1 to 1 else curYear to curMonth + 1
        val (y, m) = when {
            day.off && idx / 7 == 0 -> py to pm
            day.off -> ny to nm
            else -> curYear to curMonth
        }
        return Triple(day, y, m)
    }

    // ---------- 日付ペイン ----------

    private fun openPane(loIdx: Int, hiIdx: Int) {
        paneOpen = true
        quickOpen = false
        binding.quickPane.visibility = View.GONE
        binding.datePane.visibility = View.VISIBLE
        if (binding.datePane.height < minH) {
            binding.datePane.layoutParams =
                binding.datePane.layoutParams.apply { height = 220.dp() }
        }
        binding.paneScroll.visibility = View.VISIBLE
        updateFabMargin()

        val wdays = "日月火水木金土"
        val (sDay, sy, sm) = dateOf(loIdx)
        val (eDay, ey, em) = dateOf(hiIdx)

        val events = (loIdx..hiIdx).flatMap { i ->
                val (d, y, m) = dateOf(i)
                MockData.eventsFor(y, m, d.num)
            }.distinctBy { it.title }

        // 天気は単日選択時のみ (実アプリの DateEventsView の day-weather 行に相当)
        val weather = if (loIdx == hiIdx) MockData.weatherFor(sy, sm, sDay.num) else null
        binding.paneWeather.visibility = if (weather != null) View.VISIBLE else View.GONE
        if (weather != null) {
            binding.paneWeatherIcon.setIcon(weather.icon)
            binding.paneWeatherText.text = "${weather.text} - ${weather.max}°/${weather.min}°"
        }

        val dateText = if (loIdx == hiIdx) {
            "${sy}年 ${sm}月 ${sDay.num}日 (${wdays[loIdx % 7]})"
        } else if (sy == ey && sm == em) {
            "${sm}月 ${sDay.num}日 (${wdays[loIdx % 7]}) - ${eDay.num}日 (${wdays[hiIdx % 7]})"
        } else {
            "${sm}月 ${sDay.num}日 (${wdays[loIdx % 7]}) - ${em}月 ${eDay.num}日 (${wdays[hiIdx % 7]})"
        }
        binding.paneTitle.text = android.text.SpannableString("$dateText  ${events.size}件").apply {
            setSpan(
                android.text.style.RelativeSizeSpan(0.75f),
                dateText.length + 2, length,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }

        val inflater = LayoutInflater.from(this)
        binding.paneCards.removeAllViews()
        for (e in events) {
            val card = inflater.inflate(R.layout.item_event_card, binding.paneCards, false)
            // 時間列: 時刻/終日テキスト, 継続の縦線, 端の矢印を上から順に積む
            val col = card.findViewById<LinearLayout>(R.id.cardTimeCol)
            for (p in e.parts) {
                val v: View =
                    when (p) {
                        is MockData.TimePart.Text ->
                            TextView(this).apply {
                                text = p.value
                                textSize = 12f
                                gravity = Gravity.CENTER
                                setTextColor(Color.parseColor("#1B1B1B"))
                            }
                        MockData.TimePart.Bar ->
                            View(this).apply {
                                layoutParams = LinearLayout.LayoutParams(1.dp(), 10.dp())
                                setBackgroundColor(Color.parseColor("#8A8F98"))
                            }
                        MockData.TimePart.ArrowUp,
                        MockData.TimePart.ArrowDown,
                        ->
                            FAIconView(this).apply {
                                setIcon(if (p == MockData.TimePart.ArrowUp) "arrow-up" else "arrow-down")
                                textSize = 9f
                                setTextColor(Color.parseColor("#8A8F98"))
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT, 14.dp(),
                                )
                            }
                    }
                col.addView(v)
            }
            card.findViewById<View>(R.id.cardDot).backgroundTintList =
                android.content.res.ColorStateList.valueOf(e.color)
            card.findViewById<TextView>(R.id.cardTitle).text = e.title
            card.findViewById<TextView>(R.id.cardSub).text = e.sub
            card.findViewById<View>(R.id.cardKebab).setOnClickListener { showCardMenu() }
            card.setOnClickListener { openEventDetail() }
            binding.paneCards.addView(card)
        }
    }

    private fun closePane() {
        // ✕ = 日付のみの最小化表示 (完全には閉じない)
        binding.datePane.layoutParams =
            binding.datePane.layoutParams.apply { height = collapsedH }
        binding.paneScroll.visibility = View.GONE
        updateFabMargin()
    }

    // ---------- ドロップダウン/コンテキストメニュー ----------

    private data class MenuItem(val icon: String, val label: String, val onClick: () -> Unit)

    private fun showMenu(items: List<MenuItem>, x: Float? = null, y: Float? = null) {
        val inflater = LayoutInflater.from(this)
        binding.menuPanel.removeAllViews()
        for ((i, item) in items.withIndex()) {
            val row = inflater.inflate(R.layout.item_menu_row, binding.menuPanel, false)
            (row.findViewById<View>(R.id.menuIcon) as? FAIconView)?.setIcon(item.icon)
            row.findViewById<TextView>(R.id.menuLabel).text = item.label
            row.setOnClickListener { hideMenu(); item.onClick() }
            binding.menuPanel.addView(row)
            if (i < items.size - 1) {
                val div = View(this).apply {
                    setBackgroundColor(Color.parseColor("#E3E7EB"))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1
                    ).apply { setMargins(6.dp(), 0, 6.dp(), 0) }
                }
                binding.menuPanel.addView(div)
            }
        }
        binding.menuOverlay.visibility = View.VISIBLE
        binding.menuPanel.post {
            val lp = binding.menuPanel.layoutParams as FrameLayout.LayoutParams
            val maxX = binding.menuOverlay.width - binding.menuPanel.width - 10.dp()
            val maxY = binding.menuOverlay.height - binding.menuPanel.height - 10.dp()
            lp.leftMargin = (x?.toInt() ?: maxX).coerceIn(10.dp(), maxX)
            lp.topMargin = (y?.toInt() ?: 48.dp()).coerceIn(10.dp(), maxY)
            binding.menuPanel.layoutParams = lp
        }
    }

    private fun hideMenu() {
        binding.menuOverlay.visibility = View.GONE
    }

    private fun showViewMenu() {
        val items = when (mode) {
            Mode.MONTH -> listOf(
                MenuItem("magnifying-glass", "イベント検索") {
                    startActivity(Intent(this, EventSearchActivity::class.java))
                },
                MenuItem("wand-magic-sparkles", "自然言語で予定登録") { openQuickPane() },
                MenuItem("arrows-up-down", "縦スクロール表示にする") { mode = Mode.VERTICAL; render() },
                MenuItem("bars-staggered", "TL表示にする") { mode = Mode.WEEK; render() },
                MenuItem("gear", "個人設定") {
                    startActivity(Intent(this, ConfigActivity::class.java))
                },
            )
            Mode.VERTICAL -> listOf(
                MenuItem("calendar-days", "月表示にする") { mode = Mode.MONTH; render() },
                MenuItem("magnifying-glass", "イベント検索") {
                    startActivity(Intent(this, EventSearchActivity::class.java))
                },
                MenuItem("wand-magic-sparkles", "自然言語で予定登録") { openQuickPane() },
                MenuItem("bars-staggered", "TL表示にする") { mode = Mode.WEEK; render() },
                MenuItem("gear", "個人設定") {
                    startActivity(Intent(this, ConfigActivity::class.java))
                },
            )
            Mode.WEEK -> listOf(
                MenuItem("calendar-days", "月表示にする") { mode = Mode.MONTH; render() },
                MenuItem("arrows-up-down", "縦スクロール表示にする") { mode = Mode.VERTICAL; render() },
                MenuItem("magnifying-glass", "イベント検索") {
                    startActivity(Intent(this, EventSearchActivity::class.java))
                },
                MenuItem("wand-magic-sparkles", "自然言語で予定登録") { openQuickPane() },
                MenuItem("gear", "個人設定") {
                    startActivity(Intent(this, ConfigActivity::class.java))
                },
            )
        }
        showMenu(items)
    }

    private fun showDayContextMenu(x: Float? = null, y: Float? = null) {
        showMenu(listOf(
            MenuItem("pencil", "予定を作成") {
                startActivity(Intent(this, EventFormActivity::class.java).putExtra("mode", "create"))
            },
            MenuItem("list-check", "タスクを作成") {
                startActivity(Intent(this, EventFormActivity::class.java).putExtra("mode", "task"))
            },
            MenuItem("note-sticky", "テンプレートで作成") {
                startActivity(Intent(this, TemplateListActivity::class.java))
            },
        ), x = x, y = y)
    }

    private fun showCardMenu() {
        showMenu(listOf(
            MenuItem("pencil", "予定を編集") {
                startActivity(Intent(this, EventFormActivity::class.java).putExtra("mode", "edit"))
            },
            MenuItem("copy", "複製") {},
            MenuItem("trash", "削除") {},
        ))
    }

    private fun showCalListMenu() {
        showMenu(listOf(
            MenuItem("plus", "カレンダーを作成") {
                startActivity(Intent(this, CalendarCreatorActivity::class.java))
            },
            MenuItem("cloud-arrow-down", "他のカレンダーを追加") {
                startActivity(Intent(this, CalendarAdderActivity::class.java))
            },
            MenuItem("eye", "全てを表示") { setAllCalendars(true) },
            MenuItem("eye-slash", "全てを非表示") { setAllCalendars(false) },
        ), x = 20f * dp)
    }

    private fun setAllCalendars(visible: Boolean) {
        MockData.calendars.forEach { it.checked = visible }
        buildNavPane()
    }

    private fun showSessionMenu() {
        showMenu(listOf(
            MenuItem("trash", "全て削除") {},
        ), x = 20f * dp)
    }

    private fun showCalRowMenu() {
        showMenu(listOf(
            MenuItem("gear", "カレンダーの詳細") {
                startActivity(Intent(this, CalendarDetailActivity::class.java))
            },
            MenuItem("share-nodes", "共有設定") {
                startActivity(Intent(this, SharingConfigActivity::class.java))
            },
            MenuItem("user-plus", "期間指定の共有") {
                startActivity(Intent(this, ShareManageActivity::class.java))
            },
            MenuItem("trash", "カレンダーを削除") {},
        ), x = 20f * dp)
    }

    // ---------- ナビペイン ----------

    private fun buildNavPane() {
        val inflater = LayoutInflater.from(this)
        binding.calListRows.removeAllViews()
        for (cal in MockData.calendars) {
            val row = inflater.inflate(R.layout.item_cal_row, binding.calListRows, false)
            val check = row.findViewById<FAIconView>(R.id.calCheck)
            check.setIcon(if (cal.checked) "square-check" else "square")
            row.findViewById<View>(R.id.calDot).backgroundTintList =
                android.content.res.ColorStateList.valueOf(cal.color)
            row.findViewById<TextView>(R.id.calName).text = cal.name
            row.findViewById<View>(R.id.calShared).visibility =
                if (cal.shared) View.VISIBLE else View.GONE
            row.findViewById<View>(R.id.calKebab).setOnClickListener { showCalRowMenu() }
            binding.calListRows.addView(row)
        }
    }

    private fun openEventDetail() {
        startActivity(Intent(this, EventDetailActivity::class.java))
    }
}
