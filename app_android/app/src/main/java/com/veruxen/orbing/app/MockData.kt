package com.veruxen.orbing.app

import android.graphics.Color

/** UI 試作用の固定データ. ロジック接続まではここから表示データを供給する. */
object MockData {
  data class Cal(
    val name: String,
    val color: Int,
    var checked: Boolean,
    val shared: Boolean,
  )

  data class Bar(
    val label: String,
    val color: Int,
    val eventId: String = "",
  )

  data class Day(
    val num: Int,
    val off: Boolean,
    val today: Boolean,
    val sel: Boolean,
    val bars: List<Bar>,
  )

  data class PaneEvent(
    val time1: String,
    val time2: String,
    val color: Int,
    val title: String,
    val sub: String,
  )

  val BROWN = Color.parseColor("#9C6B57")
  val TEAL = Color.parseColor("#7FCDCD")
  val PINK = Color.parseColor("#E8A0B4")
  val GREEN = Color.parseColor("#3FA45B")

  val calendars =
    listOf(
      Cal("メインカレンダー", TEAL, true, true),
      Cal("日本の祝日", GREEN, true, false),
      Cal("Test Calendar", BROWN, true, true),
      Cal("特別な日", PINK, true, false),
    )

  /** 2026年12月の月表示データ (Penpot スクショと同じイベント配置) */
  val monthWeeks: List<List<Day>> =
    listOf(
      listOf(
        Day(29, true, false, false, emptyList()),
        Day(30, true, false, false, emptyList()),
        Day(1, false, false, false, listOf(Bar("11月度締", BROWN), Bar("年末進行", BROWN))),
        Day(2, false, false, false, emptyList()),
        Day(3, false, false, false, listOf(Bar("📌proxa", PINK))),
        Day(4, false, false, false, listOf(Bar("冬季賞与", BROWN))),
        Day(5, false, false, false, listOf(Bar("テスト", TEAL))),
      ),
      listOf(
        Day(6, false, false, false, emptyList()),
        Day(7, false, false, false, emptyList()),
        Day(8, false, false, false, listOf(Bar("2027年度", BROWN))),
        Day(9, false, false, false, emptyList()),
        Day(10, false, false, false, emptyList()),
        Day(11, false, false, false, listOf(Bar("クライア", BROWN))),
        Day(12, false, false, false, emptyList()),
      ),
      listOf(
        Day(13, false, false, false, emptyList()),
        Day(14, false, false, false, emptyList()),
        Day(15, false, false, false, listOf(Bar("クライア", BROWN))),
        Day(16, false, false, false, emptyList()),
        Day(17, false, false, false, emptyList()),
        Day(18, false, false, false, listOf(Bar("年間プロ", BROWN))),
        Day(19, false, false, false, emptyList()),
      ),
      listOf(
        Day(20, false, false, false, emptyList()),
        Day(21, false, false, false, emptyList()),
        Day(22, false, false, false, listOf(Bar("う", TEAL), Bar("年末最終", BROWN))),
        Day(23, false, false, false, emptyList()),
        Day(24, false, false, false, listOf(Bar("う", TEAL))),
        Day(25, false, true, false, listOf(Bar("クリスマ", GREEN), Bar("オフィス", BROWN))),
        Day(26, false, false, false, listOf(Bar("え", TEAL))),
      ),
      listOf(
        Day(27, false, false, false, emptyList()),
        Day(28, false, false, false, listOf(Bar("う", TEAL), Bar("仕事納め", BROWN))),
        Day(29, false, false, false, listOf(Bar("年末年始", BROWN))),
        Day(30, false, false, false, listOf(Bar("う", TEAL))),
        Day(31, false, false, false, listOf(Bar("大晦日", GREEN))),
        Day(1, true, false, false, listOf(Bar("元日", GREEN))),
        Day(2, true, false, true, listOf(Bar("銀行休業", GREEN))),
      ),
    )

  /** モック上の「今日」 (グリッドの緑表示の基準日) */
  val MOCK_TODAY = Triple(2026, 12, 25)

  /** monthWeeks のバーを日付別に展開 (2026-12 のセル, 月外セルは隣月へ) */
  private val barMap: Map<Triple<Int, Int, Int>, List<Bar>> by lazy {
    val m = mutableMapOf<Triple<Int, Int, Int>, List<Bar>>()
    monthWeeks.forEachIndexed { wi, week ->
      week.forEachIndexed { _, day ->
        val (y, mo) =
          when {
            day.off && wi == 0 -> 2026 to 11
            day.off -> 2027 to 1
            else -> 2026 to 12
          }
        if (day.bars.isNotEmpty()) m[Triple(y, mo, day.num)] = day.bars
      }
    }
    m
  }

  /** 任意の年月の週セル列を生成する. イベントバーは monthWeeks のデータを日付で引き継ぐ */
  fun weeksOf(year: Int, month: Int): List<List<Day>> {
    val cal = java.util.Calendar.getInstance().apply { set(year, month - 1, 1) }
    val firstDow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1 // 日曜=0
    val days = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val prevDays =
      java.util.Calendar
        .getInstance()
        .apply { set(year, month - 2, 1) }
        .getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val (py, pm) = if (month == 1) year - 1 to 12 else year to month - 1
    val (ny, nm) = if (month == 12) year + 1 to 1 else year to month + 1

    val cells = mutableListOf<Day>()
    for (i in 0 until firstDow) {
      val d = prevDays - firstDow + 1 + i
      cells.add(Day(d, off = true, today = false, sel = false, bars = barMap[Triple(py, pm, d)] ?: emptyList()))
    }
    for (d in 1..days) {
      cells.add(
        Day(
          d,
          off = false,
          today = MOCK_TODAY == Triple(year, month, d),
          sel = false,
          bars = barMap[Triple(year, month, d)] ?: emptyList(),
        ),
      )
    }
    var nd = 1
    while (cells.size % 7 != 0) {
      cells.add(Day(nd, off = true, today = false, sel = false, bars = barMap[Triple(ny, nm, nd)] ?: emptyList()))
      nd++
    }
    return cells.chunked(7)
  }

  val paneEvents =
    listOf(
      PaneEvent("終日", "", GREEN, "クリスマス", "祭日を非表示にするには、Google カ…"),
      PaneEvent("15:00", "17:00", BROWN, "オフィスクリーニング・大掃除", "フロア大掃除・書類整理・ゴミ廃棄"),
      PaneEvent("18:00", "19:00", TEAL, "う", ""),
      PaneEvent("19:30", "20:30", PINK, "🍰 proxa", ""),
      PaneEvent("21:00", "22:00", BROWN, "年末タスク棚卸し", "来年の計画メモ"),
    )

  val candidates =
    listOf(
      "2026年 12月 26日 (土) 13:00 - 15:00",
      "2026年 12月 27日 (日) 10:00 - 12:00",
    )

  val alarms =
    listOf(
      Triple("📌 オフィスクリーニング・大掃除", "12/25 (金) 15:00 · 30分前 · 音と振動", "1"),
      Triple("年末進行会議", "12/28 (月) 10:00 · 10分前 · 音", "2"),
      Triple("う", "12/30 (水) 09:00 · 1時間前 · 振動", "3"),
    )
}
