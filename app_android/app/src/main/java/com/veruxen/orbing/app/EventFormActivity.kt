package com.veruxen.orbing.app

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

/** 予定/タスクフォーム. client/app の EventForm.vue の構造を再現 (UI のみ). */
class EventFormActivity : AppCompatActivity() {

    private var isTask = false
    private var selectedCal = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_event_form)

        val mode = intent.getStringExtra("mode") ?: "create"
        isTask = mode == "task"
        findViewById<TextView>(R.id.screenTitle).text = when (mode) {
            "edit" -> "イベントの編集"
            "task" -> "タスク作成"
            else -> "イベント作成"
        }
        findViewById<TextView>(R.id.screenSubtitle).text = when (mode) {
            "task" -> "新しいタスクを作成します. タスクはあなたにしか表示されません. ただし招待者には閲覧と編集の権限が与えられます."
            "edit" -> "イベントを編集します"
            else -> "新しいイベントを作成します"
        }
        findViewById<TextView>(R.id.saveLabel).text = if (mode == "edit") "更新する" else "保存"
        findViewById<View>(R.id.closeButton).setOnClickListener { finish() }

        setupCalendarPicker()
        setupDateTime()
        setupTaskFields()
        setupColors()
        setupDetailInputs()
        setupAccordion()
        setupSpinners()
        setupRows()

        findViewById<View>(R.id.cancelButton).setOnClickListener { finish() }
        findViewById<View>(R.id.saveButton).setOnClickListener { finish() }
        findViewById<View>(R.id.saveTemplate).setOnClickListener {
            Toast.makeText(this, "テンプレートとして保存しました", Toast.LENGTH_SHORT).show()
        }
    }

    // 現在の保存先 + 変更ピッカー
    private fun setupCalendarPicker() {
        val picker = findViewById<LinearLayout>(R.id.calPicker)
        val list = findViewById<LinearLayout>(R.id.calPickerList)
        list.removeAllViews()
        findViewById<View>(R.id.calColor).background =
            GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(MockData.calendars[selectedCal].color) }
        findViewById<TextView>(R.id.calName).text = MockData.calendars[selectedCal].name
        findViewById<View>(R.id.calChange).setOnClickListener {
            picker.visibility = if (picker.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        val inflater = LayoutInflater.from(this)
        MockData.calendars.forEachIndexed { i, cal ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(4, 14, 4, 14)
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cal.color) }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(12), dp(12)))
            val name = TextView(this).apply {
                text = cal.name; textSize = 13f; setTextColor(Color.parseColor("#1B1B1B"))
                setPadding(dp(8), 0, 0, 0)
            }
            row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (i == selectedCal) {
                val check = FAIconView(this).apply { setIcon("check"); textSize = 12f }
                row.addView(check, LinearLayout.LayoutParams(dp(18), dp(18)))
            }
            row.setOnClickListener {
                selectedCal = i
                picker.visibility = View.GONE
                setupCalendarPicker() // チェック表示を更新
            }
            list.addView(row)
        }
    }

    // 日付/時刻入力 → 計算結果パネル
    private fun setupDateTime() {
        val allDay = findViewById<CheckBox>(R.id.formAllDay)
        val startTime = findViewById<EditText>(R.id.startTime)
        val endTime = findViewById<EditText>(R.id.endTime)

        findViewById<EditText>(R.id.startDate).apply { setText("2026 12 25"); attachDigitField(8, ::updateResult) }
        findViewById<EditText>(R.id.endDate).apply { setText("2026 12 25"); attachDigitField(8, ::updateResult) }
        startTime.apply { setText("00 00"); attachDigitField(4, ::updateResult) }
        endTime.apply { setText("01 00"); attachDigitField(4, ::updateResult) }

        fun applyAllDay() {
            val on = allDay.isChecked
            startTime.isEnabled = !on; endTime.isEnabled = !on
            startTime.alpha = if (on) 0.5f else 1f; endTime.alpha = if (on) 0.5f else 1f
            updateResult()
        }
        allDay.setOnCheckedChangeListener { _, _ -> applyAllDay() }
        applyAllDay()
    }

    /** 数字だけを残し桁数ごとに空白区切りで表示する (EventForm.vue の formatDateField/TimeField) */
    private fun EditText.attachDigitField(maxLen: Int, onChange: () -> Unit) {
        var editing = false
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (editing) return
                editing = true
                val digits = s.toString().replace(Regex("\\D"), "").take(maxLen)
                val formatted = if (maxLen == 8) when (digits.length) {
                    8 -> "${digits.slice(0..3)} ${digits.slice(4..5)} ${digits.slice(6..7)}"
                    6 -> "${digits.slice(0..1)} ${digits.slice(2..3)} ${digits.slice(4..5)}"
                    4 -> "${digits.slice(0..1)} ${digits.slice(2..3)}"
                    else -> digits
                } else if (digits.length == 4) "${digits.slice(0..1)} ${digits.slice(2..3)}" else digits
                setText(formatted)
                setSelection(formatted.length)
                editing = false
                onChange()
            }
        })
    }

    private fun digitsOf(id: Int) = findViewById<EditText>(id).text.toString().replace(Regex("\\D"), "")

    /** dateTimeCalculator の簡易版. 開始/終了の表示文字列を更新する */
    private fun updateResult() {
        val allDay = findViewById<CheckBox>(R.id.formAllDay).isChecked
        val now = Calendar.getInstance()
        val sd = parseDate(digitsOf(R.id.startDate), now)
        val ed = parseDate(digitsOf(R.id.endDate), now, sd)
        val st = parseTime(digitsOf(R.id.startTime))
        val et = parseTime(digitsOf(R.id.endTime))
        val wdays = arrayOf("日", "月", "火", "水", "木", "金", "土")

        fun fmt(y: Int, m: Int, d: Int, h: Int, min: Int, isStart: Boolean): String {
            if (y < 0 || m < 0 || d < 0 || (!allDay && (h < 0 || min < 0))) {
                return if (allDay) "--月 --日 (--)" else "--月 --日 (--) --:--"
            }
            val cal = Calendar.getInstance().apply { set(y, m - 1, d) }
            val w = wdays[cal.get(Calendar.DAY_OF_WEEK) - 1]
            val thisYear = y == now.get(Calendar.YEAR)
            val base = when {
                isStart && thisYear -> "今年 ${m}月 ${d}日 ($w)"
                thisYear -> "${m}月 ${d}日 ($w)"
                else -> "${y}年 ${m}月 ${d}日 ($w)"
            }
            return if (allDay) base else "$base ${"%02d".format(h)}:${"%02d".format(min)}"
        }
        findViewById<TextView>(R.id.resultStart).text =
            fmt(sd[0], sd[1], sd[2], if (allDay) 0 else st[0], if (allDay) 0 else st[1], true)
        findViewById<TextView>(R.id.resultEnd).text =
            fmt(ed[0], ed[1], ed[2], if (allDay) 23 else et[0], if (allDay) 59 else et[1], false)
    }

    /** 8/6/4 桁の日付入力を [y,m,d] に. 不正は -1 */
    private fun parseDate(digits: String, now: Calendar, start: IntArray? = null): IntArray {
        return when (digits.length) {
            8 -> intArrayOf(digits.slice(0..3).toInt(), digits.slice(4..5).toInt(), digits.slice(6..7).toInt())
            6 -> intArrayOf(digits.slice(0..1).toInt() + 2000, digits.slice(2..3).toInt(), digits.slice(4..5).toInt())
            4 -> intArrayOf(now.get(Calendar.YEAR), digits.slice(0..1).toInt(), digits.slice(2..3).toInt())
            2 -> {
                val s = start ?: intArrayOf(-1, -1, -1)
                val d = digits.toInt()
                if (s[2] > 0 && d < s[2]) {
                    if (s[1] + 1 > 12) intArrayOf(s[0] + 1, 1, d) else intArrayOf(s[0], s[1] + 1, d)
                } else intArrayOf(s[0], s[1], d)
            }
            else -> intArrayOf(-1, -1, -1)
        }
    }

    private fun parseTime(digits: String): IntArray = when (digits.length) {
        4 -> intArrayOf(digits.slice(0..1).toInt(), digits.slice(2..3).toInt())
        2 -> intArrayOf(digits.toInt(), 0)
        else -> intArrayOf(-1, -1)
    }

    private fun setupTaskFields() {
        if (isTask) {
            findViewById<View>(R.id.taskDeferred).visibility = View.VISIBLE
            findViewById<View>(R.id.taskStatusBox).visibility = View.VISIBLE
            findViewById<View>(R.id.reminderSection).visibility = View.GONE
            findViewById<View>(R.id.visibilityHint).visibility = View.VISIBLE
            findViewById<Spinner>(R.id.visibility).isEnabled = false
        }
    }

    // イベントの色スウォッチ (カレンダー色 + Google イベントカラー 11 色)
    private fun setupColors() {
        val box = findViewById<LinearLayout>(R.id.colorSwatches)
        val calColor = MockData.calendars[selectedCal].color
        val colors = listOf(calColor) + listOf(
            "#a4bdfc", "#7ae7bf", "#dbadff", "#ff887c", "#fbd75b", "#ffb878",
            "#46d6db", "#e1e1e1", "#5484ed", "#51b749", "#dc2127",
        ).map { Color.parseColor(it) }
        colors.forEachIndexed { i, color ->
            val cell = android.widget.FrameLayout(this).apply {
                if (i == 0) setBackgroundResource(R.drawable.bg_swatch_ring)
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(color)
                    setStroke(dp(1), Color.parseColor("#E2E4E8"))
                }
            }
            cell.addView(dot, android.widget.FrameLayout.LayoutParams(dp(20), dp(20)).apply {
                gravity = android.view.Gravity.CENTER
            })
            cell.setOnClickListener {
                for (j in 0 until box.childCount) box.getChildAt(j).setBackgroundColor(Color.TRANSPARENT)
                cell.setBackgroundResource(R.drawable.bg_swatch_ring)
            }
            box.addView(cell, LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                marginEnd = dp(8)
            })
        }
    }

    // 場所/説明/タグ/ノートの「追加」ボタン → 入力欄に切替
    private fun setupDetailInputs() {
        fun wire(btnId: Int, boxId: Int) {
            findViewById<View>(btnId).setOnClickListener {
                findViewById<View>(btnId).visibility = View.GONE
                findViewById<View>(boxId).visibility = View.VISIBLE
            }
        }
        wire(R.id.addLocation, R.id.locationBox)
        wire(R.id.addDescription, R.id.descriptionBox)
        wire(R.id.addTag, R.id.tagBox)
        wire(R.id.addNote, R.id.noteBox)
    }

    private fun setupAccordion() {
        val body = findViewById<LinearLayout>(R.id.detailBody)
        val chevron = findViewById<FAIconView>(R.id.detailChevron)
        findViewById<View>(R.id.detailHeader).setOnClickListener {
            val open = body.visibility == View.VISIBLE
            body.visibility = if (open) View.GONE else View.VISIBLE
            chevron.setIcon(if (open) "chevron-right" else "chevron-up")
        }
    }

    private fun spinner(id: Int, items: List<String>) {
        findViewById<Spinner>(id).adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun setupSpinners() {
        spinner(R.id.timeZone, listOf("Asia/Tokyo (GMT+9:00)", "UTC (GMT+0:00)", "America/Los_Angeles (GMT-8:00)", "America/New_York (GMT-5:00)", "Europe/London (GMT+0:00)"))
        spinner(R.id.visibility, listOf("デフォルトの公開設定", "公開", "非公開"))
        spinner(R.id.recurrenceFreq, listOf("繰り返さない", "毎日", "毎週", "毎月", "毎年"))
        spinner(R.id.recOrdinalSpin, listOf("毎週", "第1", "第2", "第3", "第4", "第5", "最終"))
        spinner(R.id.recHoliday, listOf("通常どおり", "休日なら次の平日", "休日なら前の平日"))
        spinner(R.id.taskStatus, listOf("未着手", "進行中", "保留", "完了"))

        findViewById<Spinner>(R.id.recurrenceFreq).onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                findViewById<View>(R.id.recurrenceBody).visibility = if (pos == 0) View.GONE else View.VISIBLE
                findViewById<TextView>(R.id.recIntervalUnit).text = when (pos) { 1 -> "日ごと"; 2 -> "週ごと"; 3 -> "月ごと"; else -> "年ごと" }
                findViewById<View>(R.id.recWeekdays).visibility = if (pos == 2 || pos == 3) View.VISIBLE else View.GONE
                findViewById<View>(R.id.recOrdinal).visibility = if (pos == 3) View.VISIBLE else View.GONE
                findViewById<View>(R.id.recMonthDay).visibility = if (pos == 3) View.VISIBLE else View.GONE
                findViewById<View>(R.id.recMonth).visibility = if (pos == 4) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    // 通知 / 候補日程 / アラームの入力行
    private fun setupRows() {
        val inflater = LayoutInflater.from(this)
        val remRows = findViewById<LinearLayout>(R.id.reminderRows)
        val candRows = findViewById<LinearLayout>(R.id.candidateRows)
        val alarmRows = findViewById<LinearLayout>(R.id.alarmRows)
        val addReminder = findViewById<View>(R.id.addReminder)
        val units = listOf("分", "時間", "日")
        val alarmModes = listOf("音と振動", "音", "振動")

        addReminder.setOnClickListener {
            if (remRows.childCount >= 5) return@setOnClickListener
            val row = inflater.inflate(R.layout.item_reminder_row, remRows, false)
            row.findViewById<EditText>(R.id.remValue).setText("10")
            row.findViewById<Spinner>(R.id.remUnit).adapter =
                ArrayAdapter(this, android.R.layout.simple_spinner_item, units)
                    .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            row.findViewById<View>(R.id.remRemove).setOnClickListener {
                remRows.removeView(row); addReminder.visibility = View.VISIBLE
            }
            remRows.addView(row)
            if (remRows.childCount >= 5) addReminder.visibility = View.GONE
        }
        addReminder.performClick()

        findViewById<View>(R.id.addCandidate).setOnClickListener {
            val row = inflater.inflate(R.layout.item_candidate_row, candRows, false)
            row.findViewById<View>(R.id.candRemove).setOnClickListener { candRows.removeView(row) }
            candRows.addView(row)
        }

        findViewById<View>(R.id.addAlarm).setOnClickListener {
            val row = inflater.inflate(R.layout.item_alarm_edit_row, alarmRows, false)
            row.findViewById<EditText>(R.id.alarmMinutes).setText("30")
            row.findViewById<Spinner>(R.id.alarmMode).adapter =
                ArrayAdapter(this, android.R.layout.simple_spinner_item, alarmModes)
                    .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            row.findViewById<View>(R.id.alarmRemove).setOnClickListener { alarmRows.removeView(row) }
            alarmRows.addView(row)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
