package com.veruxen.orbing.app

import android.graphics.Color
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow

/** UI 試作用の固定データ + イベントのインメモリストア. ロジック接続まではここから表示データを供給する. */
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
    /** 前日・翌日にも同じイベントが続く (バーをセル端まで繋げる) */
    val contL: Boolean = false,
    val contR: Boolean = false,
    /** 生成元イベントの id (週内でレーンを揃えるため). 手書きバーは -1 */
    val eventIdx: Int = -1,
    /** タイトルテキストを出すか (帯の途中セルでは false で繰り返さない) */
    val showLabel: Boolean = true,
    /** 時間指定イベントのバーか (バースタイル DOT 設定で使う) */
    val timed: Boolean = false,
  )

  data class Day(
    val num: Int,
    val off: Boolean,
    val today: Boolean,
    val sel: Boolean,
    val bars: List<Bar>,
    /** セルが指す実日付 (年, 月, 日). 祝日判定やカスタム休日で使う */
    val ymd: Triple<Int, Int, Int> = Triple(0, 0, 0),
  )

  /** 時間列のパーツ (実アプリ DateEventsViewEventCard の timeParts に相当) */
  sealed interface TimePart {
    data class Text(val value: String) : TimePart
    object Bar : TimePart
    object ArrowUp : TimePart
    object ArrowDown : TimePart
  }

  data class PaneEvent(
    val parts: List<TimePart>,
    val color: Int,
    val title: String,
    val sub: String,
    /** 対応する MockEvent の id. 手書きバー由来は -1 */
    val eventId: Int = -1,
    /** イベントアイコン (絵文字) */
    val icon: String = "",
  )

  /** ペイン表示用モックイベント. end は表示上の最終日 (終日の排他終端は解消済み) */
  data class MockEvent(
    val title: String,
    val sub: String,
    val color: Int,
    val start: Triple<Int, Int, Int>,
    val end: Triple<Int, Int, Int>,
    val allDay: Boolean,
    val startTime: String = "",
    val endTime: String = "",
    val id: Int = 0,
    /** 保存先カレンダー (calendars の添字) */
    val calIdx: Int = 0,
    /** イベントアイコン (絵文字. 実アプリの extendedProperties.shared.icon 相当) */
    val icon: String = "",
  )

  data class Weather(val icon: String, val text: String, val max: Int, val min: Int)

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
  private fun barMapOf(evts: List<MockEvent>): Map<Triple<Int, Int, Int>, List<Bar>> {
    val m = mutableMapOf<Triple<Int, Int, Int>, MutableList<Bar>>()
    monthWeeks.forEachIndexed { wi, week ->
      week.forEachIndexed { _, day ->
        val (y, mo) =
          when {
            day.off && wi == 0 -> 2026 to 11
            day.off -> 2027 to 1
            else -> 2026 to 12
          }
        if (day.bars.isNotEmpty()) m[Triple(y, mo, day.num)] = day.bars.toMutableList()
      }
    }
    // イベントは期間中の各日にバーを展開する (複数日イベントがグリッドにも帯で出る)
    evts.forEach { e ->
      var d = e.start
      while (cmpDay(d, e.end) <= 0) {
        val list = m.getOrPut(d) { mutableListOf() }
        // 手書きバー (eventIdx<0) の省略ラベルが同じイベントを指していれば重複させない.
        // イベント同士 (複製など) は同一タイトルでも別バーとして出す
        if (list.none { b -> b.eventIdx < 0 && e.title.startsWith(b.label) }) {
          val label = if (e.icon.isEmpty()) e.title else "${e.icon} ${e.title}"
          list += Bar(label, e.color, contL = cmpDay(d, e.start) > 0, contR = cmpDay(d, e.end) < 0, eventIdx = e.id, timed = !e.allDay)
        }
        d = addDays(d, 1)
      }
    }
    return m
  }

  /** 任意の年月の週セル列を生成する. イベントバーは monthWeeks のデータを日付で引き継ぐ.
   *  weekStart は週の開始曜日 (0=日曜..6=土曜, 個人設定の週の開始曜日) */
  fun weeksOf(year: Int, month: Int, weekStart: Int = 0): List<List<Day>> {
    val cal = java.util.Calendar.getInstance().apply { set(year, month - 1, 1) }
    val firstDow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1 // 日曜=0
    val lead = (firstDow - weekStart + 7) % 7
    val days = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val prevDays =
      java.util.Calendar
        .getInstance()
        .apply { set(year, month - 2, 1) }
        .getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val (py, pm) = if (month == 1) year - 1 to 12 else year to month - 1
    val (ny, nm) = if (month == 12) year + 1 to 1 else year to month + 1

    val evts = events
    val barMap = barMapOf(evts)
    val cells = mutableListOf<Day>()
    for (i in 0 until lead) {
      val d = prevDays - lead + 1 + i
      cells.add(Day(d, off = true, today = false, sel = false, bars = barMap[Triple(py, pm, d)] ?: emptyList(), ymd = Triple(py, pm, d)))
    }
    for (d in 1..days) {
      cells.add(
        Day(
          d,
          off = false,
          today = MOCK_TODAY == Triple(year, month, d),
          sel = false,
          bars = barMap[Triple(year, month, d)] ?: emptyList(),
          ymd = Triple(year, month, d),
        ),
      )
    }
    var nd = 1
    while (cells.size % 7 != 0) {
      cells.add(Day(nd, off = true, today = false, sel = false, bars = barMap[Triple(ny, nm, nd)] ?: emptyList(), ymd = Triple(ny, nm, nd)))
      nd++
    }
    // 複数日イベントが週内で同じレーンに並ぶよう, 各行のバーを詰め直す
    // (複数日バーが先, 空きレーンは単日バーで埋める)
    return cells.chunked(7).map { week ->
      val lanes =
        week
          .flatMap { it.bars }
          .filter { it.eventIdx >= 0 && (it.contL || it.contR) }
          .map { it.eventIdx }
          .distinct()
          .sortedBy { id -> evts.find { it.id == id }?.start?.let { s -> s.first * 10000 + s.second * 100 + s.third } ?: 0 }
      if (lanes.isEmpty()) week
      else
        week.mapIndexed { col, day ->
          val singles = ArrayDeque(day.bars.filter { it.eventIdx < 0 || !(it.contL || it.contR) })
          val out = mutableListOf<Bar>()
          lanes.forEach { idx ->
            val b = day.bars.firstOrNull { it.eventIdx == idx }
            if (b != null) out += b else if (singles.isNotEmpty()) out += singles.removeFirst()
          }
          out += singles
          // 帯のタイトルは各週の左端セグメント (日曜セルまたはイベント開始日) にだけ出す
          day.copy(
            bars =
              out.map { b ->
                if (b.eventIdx >= 0 && (b.contL || b.contR)) b.copy(showLabel = !b.contL || col == 0)
                else b
              },
          )
        }
    }
  }

  /** 日本の祝日 (モック期間のみ). 個人設定の祝日色で日付数字を色付けする */
  val JP_HOLIDAYS: Set<Triple<Int, Int, Int>> =
    setOf(
      Triple(2027, 1, 1),   // 元日
      Triple(2027, 1, 11),  // 成人の日 (第2月曜)
      Triple(2027, 2, 11),  // 建国記念の日
      Triple(2027, 2, 23),  // 天皇誕生日
    )

  fun isHoliday(y: Int, m: Int, d: Int): Boolean = Triple(y, m, d) in JP_HOLIDAYS

  private fun cmpDay(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Int =
    compareValuesBy(a, b, { it.first }, { it.second }, { it.third })

  private fun addDays(t: Triple<Int, Int, Int>, n: Int): Triple<Int, Int, Int> {
    val c = java.util.GregorianCalendar(t.first, t.second - 1, t.third)
    c.add(java.util.Calendar.DAY_OF_MONTH, n)
    return Triple(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
  }

  /** モックイベント一覧 (初期値). 時間列パーツは選択日との位置関係で組み立てる */
  private val initialEvents =
    listOf(
      MockEvent("クリスマス", "祭日を非表示にするには、Google カ…", GREEN, Triple(2026, 12, 25), Triple(2026, 12, 25), true, id = 1, calIdx = 3),
      // 終日・複数日: 初日=↑|終日|線, 中日=線|終日|線, 最終日=線|終日|↓
      MockEvent("年末年始休暇", "", TEAL, Triple(2026, 12, 23), Triple(2026, 12, 27), true, id = 2),
      // 時間指定・日またぎ: 初日=↑|開始|線, 中日=線|終日|線, 最終日=線|終了|↓
      MockEvent("出張 (大阪)", "新幹線 + ホテル2泊", BROWN, Triple(2026, 12, 24), Triple(2026, 12, 26), false, "19:00", "10:00", id = 3, calIdx = 2),
      MockEvent("オフィスクリーニング・大掃除", "フロア大掃除・書類整理・ゴミ廃棄", BROWN, Triple(2026, 12, 25), Triple(2026, 12, 25), false, "15:00", "17:00", id = 4, calIdx = 2),
      MockEvent("う", "", TEAL, Triple(2026, 12, 25), Triple(2026, 12, 25), false, "18:00", "19:00", id = 5),
      MockEvent("🍰 proxa", "", PINK, Triple(2026, 12, 25), Triple(2026, 12, 25), false, "19:30", "20:30", id = 6, calIdx = 3),
      MockEvent("年末タスク棚卸し", "来年の計画メモ", BROWN, Triple(2026, 12, 25), Triple(2026, 12, 25), false, "21:00", "22:00", id = 7, calIdx = 2),
      // 複数日にわたるイベント: グリッドにも帯として出る
      MockEvent("プロジェクト中間報告", "資料作成とレビュー", PINK, Triple(2026, 12, 15), Triple(2026, 12, 17), true, id = 8, calIdx = 3),
      MockEvent("社内研修", "オンライン受講", BROWN, Triple(2026, 12, 9), Triple(2026, 12, 10), false, "13:00", "17:00", id = 9, calIdx = 2),
      // 年をまたぐ終日イベント
      MockEvent("年末年始旅行", "実家に帰省", TEAL, Triple(2026, 12, 30), Triple(2027, 1, 2), true, id = 10),
      // monthWeeks の手書きバーに対応するイベント (カードから編集/削除できるように)
      MockEvent("11月度締切", "", BROWN, Triple(2026, 12, 1), Triple(2026, 12, 1), true, id = 11, calIdx = 2),
      MockEvent("年末進行", "", BROWN, Triple(2026, 12, 1), Triple(2026, 12, 1), true, id = 12, calIdx = 2),
      MockEvent("📌proxa", "", PINK, Triple(2026, 12, 3), Triple(2026, 12, 3), true, id = 13, calIdx = 3),
      MockEvent("冬季賞与", "", BROWN, Triple(2026, 12, 4), Triple(2026, 12, 4), true, id = 14, calIdx = 2),
      MockEvent("テスト", "", TEAL, Triple(2026, 12, 5), Triple(2026, 12, 5), true, id = 15),
      MockEvent("2027年度", "", BROWN, Triple(2026, 12, 8), Triple(2026, 12, 8), true, id = 16, calIdx = 2),
      MockEvent("クライアント定例", "", BROWN, Triple(2026, 12, 11), Triple(2026, 12, 11), true, id = 17, calIdx = 2),
      MockEvent("クライアント定例", "", BROWN, Triple(2026, 12, 15), Triple(2026, 12, 15), true, id = 18, calIdx = 2),
      MockEvent("年間プロジェクト", "", BROWN, Triple(2026, 12, 18), Triple(2026, 12, 18), true, id = 19, calIdx = 2),
      MockEvent("う", "", TEAL, Triple(2026, 12, 22), Triple(2026, 12, 22), false, "18:00", "19:00", id = 20),
      MockEvent("年末最終出社", "", BROWN, Triple(2026, 12, 22), Triple(2026, 12, 22), true, id = 21, calIdx = 2),
      MockEvent("う", "", TEAL, Triple(2026, 12, 24), Triple(2026, 12, 24), false, "18:00", "19:00", id = 22),
      MockEvent("う", "", TEAL, Triple(2026, 12, 26), Triple(2026, 12, 26), false, "18:00", "19:00", id = 23),
      MockEvent("え", "", TEAL, Triple(2026, 12, 26), Triple(2026, 12, 26), false, "20:00", "21:00", id = 24),
      MockEvent("う", "", TEAL, Triple(2026, 12, 28), Triple(2026, 12, 28), false, "18:00", "19:00", id = 25),
      MockEvent("仕事納め", "", BROWN, Triple(2026, 12, 28), Triple(2026, 12, 28), true, id = 26, calIdx = 2),
      MockEvent("年末年始会議", "", BROWN, Triple(2026, 12, 29), Triple(2026, 12, 29), true, id = 27, calIdx = 2),
      MockEvent("う", "", TEAL, Triple(2026, 12, 30), Triple(2026, 12, 30), false, "18:00", "19:00", id = 28),
      MockEvent("大晦日", "", GREEN, Triple(2026, 12, 31), Triple(2026, 12, 31), true, id = 29, calIdx = 1),
      MockEvent("元日", "", GREEN, Triple(2027, 1, 1), Triple(2027, 1, 1), true, id = 30, calIdx = 1),
      MockEvent("銀行休業", "", GREEN, Triple(2027, 1, 2), Triple(2027, 1, 2), true, id = 31, calIdx = 1),
    )

  /** イベントのインメモリストア. UI はこのフローを collect して変更を反映する */
  val eventFlow = MutableStateFlow(initialEvents)

  /** 現在のイベント一覧 (内部参照用) */
  private val events get() = eventFlow.value

  private val nextId = AtomicInteger(initialEvents.maxOf { it.id } + 1)

  fun eventById(id: Int): MockEvent? = events.find { it.id == id }

  /** 新規追加して採番した id を返す */
  fun addEvent(e: MockEvent): Int {
    val id = nextId.getAndIncrement()
    eventFlow.value = events + e.copy(id = id)
    return id
  }

  fun updateEvent(e: MockEvent) {
    eventFlow.value = events.map { if (it.id == e.id) e else it }
  }

  /** id <= 0 なら追加, それ以外は更新 */
  fun saveEvent(e: MockEvent): Int = if (e.id <= 0) addEvent(e) else e.id.also { updateEvent(e) }

  fun deleteEvent(id: Int) {
    eventFlow.value = events.filterNot { it.id == id }
  }

  /** 複製して採番した id を返す */
  fun duplicateEvent(id: Int): Int? {
    val src = eventById(id) ?: return null
    val newId = nextId.getAndIncrement()
    eventFlow.value = events + src.copy(id = newId)
    return newId
  }

  /**
   * 指定日に表示する予定カードを返す.
   * 終日: 継続側を縦線, 開始日の上に上矢印, 終了日の下に下矢印.
   * 時間指定の日またぎ: 継続側は終日と同じく縦線.
   */
  fun eventsFor(y: Int, m: Int, d: Int): List<PaneEvent> {
    val day = Triple(y, m, d)
    val covering = events.filter { cmpDay(it.start, day) <= 0 && cmpDay(day, it.end) <= 0 }
    val barOnly =
      (barMapOf(events)[day] ?: emptyList())
        // バーのラベルは省略形なので前方一致で重複を除外する
        .filter { bar -> covering.none { it.title.startsWith(bar.label) } }
        .map { bar -> PaneEvent(listOf(TimePart.Text("終日")), bar.color, bar.label, "") }
    return covering
      .map { e ->
        val first = cmpDay(day, e.start) == 0
        val last = cmpDay(day, e.end) == 0
        val parts =
          if (e.allDay) {
            if (first && last) listOf(TimePart.Text("終日"))
            else
              listOf(
                if (first) TimePart.ArrowUp else TimePart.Bar,
                TimePart.Text("終日"),
                if (last) TimePart.ArrowDown else TimePart.Bar,
              )
          } else {
            if (first && last) listOf(TimePart.Text(e.startTime), TimePart.Text(e.endTime))
            else if (first) listOf(TimePart.ArrowUp, TimePart.Text(e.startTime), TimePart.Bar)
            else if (last) listOf(TimePart.Bar, TimePart.Text(e.endTime), TimePart.ArrowDown)
            else listOf(TimePart.Bar, TimePart.Text("終日"), TimePart.Bar)
          }
        PaneEvent(parts, e.color, e.title, e.sub, e.id, e.icon)
      } + barOnly
  }

  /** 今日を含む向こう7日分のモック予報 (実アプリは Open-Meteo から取得) */
  private val weatherForecast =
    listOf(
      Weather("sun", "快晴", 12, 2),
      Weather("cloud-sun", "晴れ時々曇り", 11, 3),
      Weather("cloud", "曇り", 9, 4),
      Weather("cloud-rain", "雨", 8, 5),
      Weather("cloud-showers-heavy", "激しい雨", 7, 4),
      Weather("sun", "快晴", 10, 1),
      Weather("snowflake", "雪", 3, -2),
    )

  private fun epochDay(t: Triple<Int, Int, Int>): Long =
    java.util.GregorianCalendar(t.first, t.second - 1, t.third).timeInMillis / 86_400_000L

  /** 選択日の天気. 実アプリの WEATHER_FORECAST_DAYS (今日+6日) に倣い範囲外は null */
  fun weatherFor(y: Int, m: Int, d: Int): Weather? {
    val diff = (epochDay(Triple(y, m, d)) - epochDay(MOCK_TODAY)).toInt()
    return weatherForecast.getOrNull(diff)
  }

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
