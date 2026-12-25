package com.veruxen.orbing.app

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** ✕ ヘッダーの共通セットアップ */
private fun AppCompatActivity.bindScreen(title: String) {
    findViewById<TextView>(R.id.screenTitle).text = title
    findViewById<View>(R.id.closeButton).setOnClickListener { finish() }
}

private fun android.content.Context.dpi(v: Int) =
    (v * resources.displayMetrics.density).toInt()

class TemplateListActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_templates)
        bindScreen("テンプレート")
    }
}

class EventSearchActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        bindScreen("イベント検索")
    }
}

class QuickAddActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quickadd)
        bindScreen("自然言語で予定登録")
    }
}

class CalendarDetailActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar_detail)
        bindScreen("カレンダーの詳細")

        val chips = findViewById<LinearLayout>(R.id.colorChips)
        for (c in intArrayOf(
            0xFFEF5350.toInt(), 0xFFE8A0B4.toInt(), 0xFF7FCDCD.toInt(),
            0xFF9C6B57.toInt(), 0xFF3FA45B.toInt(), 0xFF5B8DEF.toInt(),
            0xFFFFB74D.toInt(),
        )) {
            val chip = View(this).apply {
                background = GradientDrawable().apply { cornerRadius = 12 * resources.displayMetrics.density; setColor(c) }
                layoutParams = LinearLayout.LayoutParams(dpi(24), dpi(24)).apply {
                    marginEnd = dpi(10)
                }
            }
            chips.addView(chip)
        }

        val rows = findViewById<LinearLayout>(R.id.detailRows)
        val inflater = LayoutInflater.from(this)
        for (label in listOf("説明", "タイムゾーン", "デフォルトの公開範囲")) {
            val row = inflater.inflate(R.layout.item_form_row, rows, false)
            row.findViewById<TextView>(R.id.rowLabel).text = label
            rows.addView(row)
        }
    }
}

class SharingConfigActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sharing_config)
        bindScreen("共有設定")

        val rows = findViewById<LinearLayout>(R.id.memberRows)
        val inflater = LayoutInflater.from(this)
        for (m in listOf("user@example.com  編集可", "team@example.com  閲覧のみ")) {
            val row = inflater.inflate(R.layout.item_form_row, rows, false)
            row.findViewById<TextView>(R.id.rowLabel).text = m
            row.findViewById<FAIconView>(R.id.rowIcon).apply {
                visibility = View.VISIBLE
                setIcon("xmark")
            }
            rows.addView(row)
        }
    }
}

class ShareManageActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_share_manage)
        bindScreen("期間指定の共有")
    }
}

class CalendarCreatorActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar_creator)
        bindScreen("カレンダーを作成")

        val chips = findViewById<LinearLayout>(R.id.creatorChips)
        for (c in intArrayOf(
            0xFFEF5350.toInt(), 0xFFE8A0B4.toInt(), 0xFF7FCDCD.toInt(),
            0xFF9C6B57.toInt(), 0xFF3FA45B.toInt(), 0xFF5B8DEF.toInt(),
            0xFFFFB74D.toInt(),
        )) {
            val chip = View(this).apply {
                background = GradientDrawable().apply {
                    cornerRadius = 12 * resources.displayMetrics.density; setColor(c)
                }
                layoutParams = LinearLayout.LayoutParams(dpi(24), dpi(24)).apply {
                    marginEnd = dpi(10)
                }
            }
            chips.addView(chip)
        }
    }
}

class CalendarAdderActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar_adder)
        bindScreen("他のカレンダーを追加")

        val rows = findViewById<LinearLayout>(R.id.adderRows)
        val inflater = LayoutInflater.from(this)
        for ((icon, label) in listOf(
            "google" to "Google カレンダー",
            "microsoft" to "Outlook / Microsoft",
            "link" to "URL で追加 (iCal)",
        )) {
            val row = inflater.inflate(R.layout.item_form_row, rows, false)
            row.findViewById<TextView>(R.id.rowLabel).text = label
            row.findViewById<FAIconView>(R.id.rowIcon).apply {
                visibility = View.VISIBLE
                setIcon(icon)
            }
            rows.addView(row)
        }
    }
}

class SetAlarmsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_set_alarms)
        bindScreen("アラーム一覧")

        val rows = findViewById<LinearLayout>(R.id.alarmRows)
        val inflater = LayoutInflater.from(this)
        for ((title, detail, _) in MockData.alarms) {
            val row = inflater.inflate(R.layout.item_alarm_row, rows, false)
            row.findViewById<TextView>(R.id.alarmTitle).text = title
            row.findViewById<TextView>(R.id.alarmDetail).text = detail
            rows.addView(row)
        }
    }
}

class ConfigActivity : AppCompatActivity() {

    private data class Section(val icon: String, val title: String, val body: List<Pair<String, String>>)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)
        bindScreen("個人設定")

        val sections = listOf(
            Section("sliders", "アラーム", listOf("link" to "アラームを管理", "clock" to "デフォルトのアラート: 10分前 音")),
            Section("eye", "表示", listOf("palette" to "テーマ", "globe" to "言語", "calendar-days" to "週の開始曜日")),
            Section("calendar-days", "カレンダー", listOf("square-check" to "週末を表示", "square-check" to "祝日を表示")),
            Section("image", "写真共有", listOf("link" to "アルバム連携")),
            Section("users", "連絡先連携", listOf("link" to "連絡先を接続")),
            Section("microsoft", "Teams 連携", listOf("link" to "Teams を接続")),
            Section("cloud", "天気", listOf("location-dot" to "地域設定")),
            Section("arrows-rotate", "クラウド同期", listOf("rotate" to "同期間隔")),
            Section("robot", "解析モデル", listOf("gear" to "モデル設定")),
            Section("bell", "通知設定", listOf("clock" to "通知タイミング")),
            Section("rotate", "同期設定", listOf("arrows-rotate" to "同期設定を開く")),
            Section("database", "データ管理", listOf("trash" to "キャッシュを削除")),
        )

        val container = findViewById<LinearLayout>(R.id.configSections)
        val inflater = LayoutInflater.from(this)
        for ((i, sec) in sections.withIndex()) {
            val card = inflater.inflate(R.layout.item_config_section, container, false)
            card.findViewById<FAIconView>(R.id.sectionIcon).setIcon(sec.icon)
            card.findViewById<TextView>(R.id.sectionTitle).text = sec.title
            val body = card.findViewById<LinearLayout>(R.id.sectionBody)
            val chevron = card.findViewById<FAIconView>(R.id.sectionChevron)
            card.findViewById<View>(R.id.sectionHeader).setOnClickListener {
                val open = body.visibility == View.VISIBLE
                body.visibility = if (open) View.GONE else View.VISIBLE
                chevron.setIcon(if (open) "chevron-down" else "chevron-up")
            }
            for ((icon, label) in sec.body) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(8, 20, 8, 20)
                }
                val ic = FAIconView(this).apply {
                    setIcon(icon)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    layoutParams = LinearLayout.LayoutParams(dpi(18), dpi(18))
                }
                val tv = TextView(this).apply {
                    text = label
                    textSize = 14f
                    setTextColor(if (label == "アラームを管理") Color.parseColor("#5B8DEF") else Color.parseColor("#1B1B1B"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dpi(10)
                    }
                    if (label == "アラームを管理") {
                        setOnClickListener {
                            startActivity(Intent(this@ConfigActivity, SetAlarmsActivity::class.java))
                        }
                    }
                }
                row.addView(ic)
                row.addView(tv)
                body.addView(row)
            }
            if (i == 0) {
                body.visibility = View.VISIBLE
                chevron.setIcon("chevron-up")
            }
            container.addView(card)
        }
    }
}
