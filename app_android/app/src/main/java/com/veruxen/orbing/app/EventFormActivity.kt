package com.veruxen.orbing.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class EventFormActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_event_form)

        val mode = intent.getStringExtra("mode") ?: "create"
        findViewById<TextView>(R.id.screenTitle).text = when (mode) {
            "edit" -> "予定の編集"
            "task" -> "タスクの作成"
            else -> "予定の作成"
        }
        findViewById<View>(R.id.closeButton).setOnClickListener { finish() }

        val rows = findViewById<LinearLayout>(R.id.formRows)
        val inflater = LayoutInflater.from(this)
        val labels = if (mode == "task") listOf(
            "2026/12/25", "終日 ☐", "カレンダー", "色",
            "繰り返し: しない", "アラート: 1回 音と振動", "公開",
        ) else listOf(
            "2026/12/25  15:00 - 17:00", "終日 ☐", "繰り返し", "場所",
            "参加者", "メモ", "添付", "カレンダー", "色",
            "公開", "アラート: 30分前 音と振動", "詳細設定",
        )
        for (label in labels) {
            val row = inflater.inflate(R.layout.item_form_row, rows, false)
            row.findViewById<TextView>(R.id.rowLabel).text = label
            rows.addView(row)
        }

        findViewById<View>(R.id.saveButton).setOnClickListener { finish() }
    }
}
