package com.veruxen.orbing.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class EventDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_event_detail)

        findViewById<TextView>(R.id.screenTitle).text = "予定の詳細"
        findViewById<View>(R.id.closeButton).setOnClickListener { finish() }

        // 編集アクションをヘッダー右に配置
        val action = findViewById<android.widget.FrameLayout>(R.id.headerAction)
        val edit = LayoutInflater.from(this).inflate(R.layout.view_fa_icon, action, false)
        (edit as FAIconView).apply {
            setIcon("pencil")
            setOnClickListener {
                startActivity(Intent(this@EventDetailActivity, EventFormActivity::class.java)
                    .putExtra("mode", "edit"))
            }
        }
        action.addView(edit)

        val inflater = LayoutInflater.from(this)
        val cards = findViewById<LinearLayout>(R.id.infoCards)
        val infos = listOf(
            Triple("users", "参加者: なし", 0),
            Triple("note-sticky", "メモ: フロア大掃除・書類整理・ゴミ廃棄", 0),
            Triple("bell", "30分前", 0),
            Triple("tag", "Test Calendar", MockData.BROWN),
        )
        for ((icon, label, color) in infos) {
            val row = inflater.inflate(R.layout.item_info_card, cards, false)
            row.findViewById<FAIconView>(R.id.infoIcon).setIcon(icon)
            row.findViewById<TextView>(R.id.infoLabel).text = label
            if (color != 0) row.findViewById<TextView>(R.id.infoLabel).setTextColor(color)
            cards.addView(row)
        }

        // 候補日程アコーディオン
        val body = findViewById<LinearLayout>(R.id.candBody)
        val chevron = findViewById<FAIconView>(R.id.candChevron)
        findViewById<View>(R.id.candHeader).setOnClickListener {
            val open = body.visibility == View.VISIBLE
            body.visibility = if (open) View.GONE else View.VISIBLE
            chevron.setIcon(if (open) "chevron-down" else "chevron-up")
        }
        for (c in MockData.candidates) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 8)
            }
            val label = TextView(this).apply {
                text = c
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btn = TextView(this).apply {
                text = "確定"
                textSize = 13f
                setTextColor(Color.WHITE)
                gravity = android.view.Gravity.CENTER
                setPadding(28, 14, 28, 14)
                setBackgroundResource(R.drawable.bg_button_primary)
            }
            row.addView(label)
            row.addView(btn)
            body.addView(row)
        }
    }
}
