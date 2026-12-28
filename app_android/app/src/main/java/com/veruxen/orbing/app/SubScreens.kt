package com.veruxen.orbing.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar

// ---------- 共通枠 (✕ ヘッダー + スクロール本体) ----------

@Composable
fun ScreenFrame(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(orb.bg)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = orb.text,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            action?.invoke()
            FaButton("xmark", onClick = onBack)
        }
        subtitle?.let {
            Text(it, fontSize = 11.sp, color = orb.textLight,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
        }
        Column(Modifier.weight(1f), content = content)
    }
}

/** 枠付きフィールド行 (item_form_row / 各種フィールド相当) */
@Composable
fun FieldRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .fieldBg()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = orb.text, modifier = Modifier.weight(1f))
        icon?.let { Fa(it, size = 15.sp, modifier = Modifier.padding(end = 2.dp)) }
    }
}

@Composable
fun FormLabel(text: String, icon: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        icon?.let { Fa(it, size = 9.sp, color = orb.textLight) }
        Text(text, fontSize = 11.sp, color = orb.textLight,
            modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp))
    }
}

/** Spinner の Compose 版 (フィールド + DropdownMenu) */
@Composable
fun FormSpinner(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .fieldBg()
                .then(if (enabled) Modifier.clickable { open = true } else Modifier)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(options.getOrElse(selected) { "" }, fontSize = 13.sp, color = orb.text,
                modifier = Modifier.weight(1f))
            Fa("chevron-down", size = 11.sp, color = orb.textLight)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = orb.bg,
        ) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(
                    text = { Text(o, fontSize = 13.sp, color = orb.text) },
                    onClick = { open = false; onSelect(i) },
                )
            }
        }
    }
}

/** 薄い入力欄 (bg_field 相当) */
@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    bordered: Boolean = true,
    minLines: Int = 1,
    fontSize: Int = 13,
    enabled: Boolean = true,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        minLines = minLines,
        textStyle = TextStyle(fontSize = fontSize.sp, color = orb.text),
        modifier = modifier
            .fillMaxWidth()
            .then(if (bordered) Modifier.fieldBorder() else Modifier.fieldBg())
            .padding(10.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, fontSize = fontSize.sp, color = orb.textLight)
                inner()
            }
        },
    )
}

// ---------- 予定の詳細 ----------

/** 詳細画面の日時行: "12/25 (木) 15:00 - 17:00" / "12/23 (水) - 12/27 (日) 終日" */
private fun eventDateLine(ev: MockData.MockEvent): String {
    val wdays = "日月火水木金土"
    fun wday(t: Triple<Int, Int, Int>): Char {
        val c = Calendar.getInstance().apply { set(t.first, t.second - 1, t.third) }
        return wdays[c.get(Calendar.DAY_OF_WEEK) - 1]
    }
    val date =
        if (ev.start == ev.end) {
            "${ev.start.second}/${ev.start.third} (${wday(ev.start)})"
        } else {
            "${ev.start.second}/${ev.start.third} (${wday(ev.start)}) - ${ev.end.second}/${ev.end.third} (${wday(ev.end)})"
        }
    return if (ev.allDay) "$date 終日" else "$date ${ev.startTime} - ${ev.endTime}"
}

@Composable
fun EventDetailScreen(eventId: Int, vm: MainViewModel, onBack: () -> Unit, onNav: (Route) -> Unit) {
    var candOpen by remember { mutableStateOf(true) }
    val events by vm.events.collectAsStateWithLifecycle()
    val ev = events.find { it.id == eventId }
    ScreenFrame(
        title = "予定の詳細",
        onBack = onBack,
        action = {
            if (ev != null) {
                FaButton("pencil", onClick = { onNav(Route.EventForm("edit", eventId)) }, size = 16.sp)
                FaButton("trash", onClick = { vm.deleteEvent(eventId); onBack() }, size = 16.sp)
            }
        },
    ) {
        if (ev == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("この予定はありません", fontSize = 14.sp, color = orb.textLight)
            }
            return@ScreenFrame
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(top = 8.dp, start = 16.dp)) {
                Text(eventDateLine(ev), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = orb.text)
            }
            Row(
                Modifier.padding(top = 10.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Fa("thumbtack", Modifier.size(18.dp), size = 15.sp)
                Text(ev.title, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    color = orb.text, modifier = Modifier.padding(start = 10.dp))
            }
            Row(Modifier.padding(top = 10.dp).padding(horizontal = 16.dp)) {
                listOf("参加", "不参加").forEachIndexed { i, label ->
                    if (i > 0) Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.weight(1f).height(40.dp).fieldBg().clickable {},
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontSize = 14.sp, color = orb.text) }
                }
            }
            Column(Modifier.padding(top = 12.dp).padding(horizontal = 12.dp)) {
                val infoRows = buildList {
                    add(Triple("users", "参加者: なし", null))
                    if (ev.sub.isNotEmpty()) add(Triple("note-sticky", "メモ: ${ev.sub}", null))
                    val cal = MockData.calendars.getOrNull(ev.calIdx)
                    if (cal != null) add(Triple("tag", cal.name, Color(ev.color)))
                }
                infoRows.forEach { (icon, label, color) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(44.dp)
                            .cardBg()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa(icon, Modifier.size(18.dp), size = 14.sp)
                        Text(label, fontSize = 13.sp, color = color ?: orb.text,
                            modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            // 候補日程アコーディオン
            Column(
                Modifier
                    .padding(top = 10.dp)
                    .padding(horizontal = 12.dp)
                    .cardBg()
                    .padding(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable { candOpen = !candOpen },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("clock", Modifier.size(16.dp), size = 14.sp)
                    Text("候補日程", fontSize = 14.sp, color = orb.text,
                        modifier = Modifier.weight(1f).padding(start = 10.dp))
                    Fa(if (candOpen) "chevron-down" else "chevron-up",
                        Modifier.size(18.dp), size = 13.sp)
                }
                if (candOpen) {
                    Column(Modifier.padding(top = 10.dp)) {
                        MockData.candidates.forEach { c ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(c, fontSize = 13.sp, color = orb.text, modifier = Modifier.weight(1f))
                                Box(
                                    Modifier.primaryBg().padding(horizontal = 28.dp, vertical = 14.dp),
                                ) { Text("確定", fontSize = 13.sp, color = orb.textOnPrimary) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- 予定/タスクフォーム ----------

@Composable
fun EventFormScreen(mode: String, eventId: Int, vm: MainViewModel, onBack: () -> Unit) {
    val isTask = mode == "task"
    val editing = remember { if (eventId >= 0) vm.eventById(eventId) else null }
    // 新規作成時は選択日 (なければモックの今日) を既定日にする
    val defDate = remember { vm.ui.value.sel?.let { vm.dateOf(it.first) } ?: MockData.MOCK_TODAY }
    fun fmtDate(t: Triple<Int, Int, Int>): String =
        formatDateDigits("${t.first}${"%02d".format(t.second)}${"%02d".format(t.third)}", 8)
    var selectedCal by remember { mutableIntStateOf(editing?.calIdx ?: 0) }
    var calPickerOpen by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var allDay by remember { mutableStateOf(editing?.allDay ?: true) }
    var startDate by remember { mutableStateOf(fmtDate(editing?.start ?: defDate)) }
    var endDate by remember { mutableStateOf(fmtDate(editing?.end ?: defDate)) }
    var startTime by remember { mutableStateOf(editing?.startTime?.let { formatDateDigits(it, 4) } ?: "00 00") }
    var endTime by remember { mutableStateOf(editing?.endTime?.let { formatDateDigits(it, 4) } ?: "01 00") }
    var desc by remember { mutableStateOf(editing?.sub ?: "") }
    // カレンダー色以外が選ばれた時のイベント個別色
    var colorOverride by remember {
        mutableStateOf(
            editing?.color?.takeIf { c -> c != MockData.calendars.getOrNull(editing.calIdx)?.color },
        )
    }
    var taskDeferred by remember { mutableStateOf(true) }
    var taskStatus by remember { mutableIntStateOf(0) }
    var swatchSel by remember { mutableIntStateOf(0) }
    var showLocation by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(desc.isNotEmpty()) }
    var showTag by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var detailOpen by remember { mutableStateOf(false) }
    var tz by remember { mutableIntStateOf(0) }
    var vis by remember { mutableIntStateOf(0) }
    var freq by remember { mutableIntStateOf(0) }
    var ordinal by remember { mutableIntStateOf(0) }
    var holiday by remember { mutableIntStateOf(0) }
    var savedToast by remember { mutableStateOf(false) }

    ScreenFrame(
        title = when (mode) {
            "edit" -> "イベントの編集"
            "task" -> "タスク作成"
            else -> "イベント作成"
        },
        onBack = onBack,
        subtitle = when (mode) {
            "task" -> "新しいタスクを作成します. タスクはあなたにしか表示されません. ただし招待者には閲覧と編集の権限が与えられます."
            "edit" -> "イベントを編集します"
            else -> "新しいイベントを作成します"
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 16.dp),
        ) {
            // アイコンとタイトル
            FormLabel("アイコンとタイトル")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).background(orb.primary, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("📌", fontSize = 20.sp) }
                var t by remember { mutableStateOf(title) }
                FormField(t, { title = it; t = it }, hint = "イベントのタイトル",
                    fontSize = 15, modifier = Modifier.padding(start = 8.dp))
            }

            // 現在の保存先
            FormLabel("現在の保存先")
            Row(
                Modifier.fillMaxWidth().fieldBorder().padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.colorDot(12.dp, Color(MockData.calendars[selectedCal].color)))
                Text(MockData.calendars[selectedCal].name, fontSize = 13.sp, color = orb.text,
                    modifier = Modifier.weight(1f).padding(start = 8.dp))
                Row(
                    Modifier.height(40.dp).clickable { calPickerOpen = !calPickerOpen }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("arrows-rotate", size = 10.sp, color = orb.text)
                    Text("変更", fontSize = 11.sp, color = orb.text,
                        modifier = Modifier.padding(start = 4.dp))
                }
            }
            if (calPickerOpen) {
                Column(Modifier.fillMaxWidth().fieldBorder().padding(10.dp)) {
                    FormLabel("保存先...")
                    MockData.calendars.forEachIndexed { i, cal ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { selectedCal = i; calPickerOpen = false }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.colorDot(12.dp, Color(cal.color)))
                            Text(cal.name, fontSize = 13.sp, color = orb.text,
                                modifier = Modifier.weight(1f).padding(start = 8.dp))
                            if (i == selectedCal) Fa("check", size = 12.sp)
                        }
                    }
                }
            }

            // 終日
            Row(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .fieldBorder()
                    .clickable { allDay = !allDay }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = allDay,
                    onCheckedChange = { allDay = it },
                    colors = CheckboxDefaults.colors(checkedColor = orb.primary),
                )
                Text("終日", fontSize = 13.sp, color = orb.text)
            }

            // 開始/終了日時
            DateTimeRow(
                label = "開始年月日",
                date = startDate,
                onDate = { startDate = formatDateDigits(it, 8) },
                time = startTime,
                onTime = { startTime = formatDateDigits(it, 4) },
                timeEnabled = !allDay,
            )
            DateTimeRow(
                label = "終了年月日",
                date = endDate,
                onDate = { endDate = formatDateDigits(it, 8) },
                time = endTime,
                onTime = { endTime = formatDateDigits(it, 4) },
                timeEnabled = !allDay,
            )

            // 計算結果パネル
            val (rs, re) = calcResult(allDay, startDate, endDate, startTime, endTime)
            Column(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .fieldBg()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(rs, fontSize = 13.sp, color = orb.text)
                Fa("angles-down", size = 11.sp, color = orb.textLight)
                Text(re, fontSize = 13.sp, color = orb.text)
            }

            // タスク: 繰越 + ステータス
            if (isTask) {
                Row(
                    Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .fieldBorder()
                        .clickable { taskDeferred = !taskDeferred }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = taskDeferred, onCheckedChange = { taskDeferred = it },
                        colors = CheckboxDefaults.colors(checkedColor = orb.primary))
                    Text("未完了のとき翌日へ持ち越す", fontSize = 13.sp, color = orb.text)
                }
                FormLabel("タスクのステータス")
                FormSpinner(listOf("未着手", "進行中", "保留", "完了"), taskStatus, { taskStatus = it })
            }

            // イベントの色
            Column(Modifier.padding(top = 10.dp)) {
                FormLabel("イベントの色", icon = "palette")
                Row(Modifier.padding(4.dp)) {
                    val calColor = Color(MockData.calendars[selectedCal].color)
                    val colors = listOf(calColor) + listOf(
                        "#a4bdfc", "#7ae7bf", "#dbadff", "#ff887c", "#fbd75b", "#ffb878",
                        "#46d6db", "#e1e1e1", "#5484ed", "#51b749", "#dc2127",
                    ).map { Color(android.graphics.Color.parseColor(it)) }
                    colors.forEachIndexed { i, c ->
                        Box(
                            Modifier
                                .padding(end = 8.dp)
                                .size(28.dp)
                                .then(if (i == swatchSel) Modifier.swatchRing() else Modifier)
                                .clickable {
                                    swatchSel = i
                                    colorOverride = if (i == 0) null else colors[i].toArgb()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.colorDot(20.dp, c, strokeDivider = true))
                        }
                    }
                }
            }

            // 場所 / 説明 / タグ / ノート
            Column(Modifier.padding(top = 10.dp)) {
                AddField("場所を追加", "location-dot", showLocation, { showLocation = true }) {
                    var v by remember { mutableStateOf("") }
                    FormField(v, { v = it }, hint = "Google Maps の URL または場所の名前")
                }
                AddField("説明を追加", "align-left", showDescription, { showDescription = true }) {
                    FormField(desc, { desc = it }, hint = "イベントの説明", minLines = 3)
                }
                AddField("タグを追加", "tag", showTag, { showTag = true }) {
                    var v by remember { mutableStateOf("") }
                    FormField(v, { v = it }, hint = "空白またはカンマ区切り (例: 仕事, 買い物)")
                }
                AddField("ノートを追加", "file-shield", showNote, { showNote = true }) {
                    var v by remember { mutableStateOf("") }
                    FormField(v, { v = it }, hint = "自分だけに表示されます", minLines = 3)
                }
            }

            // 詳細設定アコーディオン
            Row(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable { detailOpen = !detailOpen },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("詳細設定", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = orb.text,
                    modifier = Modifier.weight(1f))
                Fa(if (detailOpen) "chevron-up" else "chevron-right",
                    Modifier.size(18.dp), size = 13.sp, color = orb.textLight)
            }

            if (detailOpen) {
                FormLabel("招待するユーザー", icon = "user-plus")
                var attendee by remember { mutableStateOf("") }
                FormField(attendee, { attendee = it }, hint = "名前またはメールアドレス", bordered = false)

                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("タイムゾーン", icon = "clock")
                    FormSpinner(
                        listOf(
                            "Asia/Tokyo (GMT+9:00)", "UTC (GMT+0:00)",
                            "America/Los_Angeles (GMT-8:00)", "America/New_York (GMT-5:00)",
                            "Europe/London (GMT+0:00)",
                        ),
                        tz, { tz = it },
                    )
                }

                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("公開設定", icon = "user-lock")
                    FormSpinner(
                        listOf("デフォルトの公開設定", "公開", "非公開"),
                        if (isTask) 2 else vis, { vis = it },
                        enabled = !isTask,
                    )
                    if (isTask) FormLabel("タスクの公開設定は変更できません")
                }

                // 繰り返し
                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("繰り返し", icon = "arrows-rotate")
                    FormSpinner(
                        listOf("繰り返さない", "毎日", "毎週", "毎月", "毎年"),
                        freq, { freq = it },
                    )
                    if (freq != 0) {
                        Column(Modifier.padding(top = 6.dp).fillMaxWidth().fieldBorder().padding(10.dp)) {
                            FormLabel("間隔")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                var v by remember { mutableStateOf("1") }
                                FormField(v, { v = it.filter(Char::isDigit) },
                                    modifier = Modifier.width(70.dp), bordered = false)
                                Text(
                                    when (freq) {
                                        1 -> "日ごと"; 2 -> "週ごと"; 3 -> "月ごと"; else -> "年ごと"
                                    },
                                    fontSize = 12.sp, color = orb.text,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            if (freq == 2 || freq == 3) {
                                FormLabel("曜日")
                                Row {
                                    "日月火水木金土".forEach { w ->
                                        var c by remember { mutableStateOf(false) }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(c, { c = it },
                                                colors = CheckboxDefaults.colors(checkedColor = orb.primary))
                                            Text(w.toString(), fontSize = 12.sp, color = orb.text)
                                        }
                                    }
                                }
                            }
                            if (freq == 3) {
                                FormLabel("曜日の位置")
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FormSpinner(
                                        listOf("毎週", "第1", "第2", "第3", "第4", "第5", "最終"),
                                        ordinal, { ordinal = it },
                                        modifier = Modifier.width(110.dp),
                                    )
                                    Text("の曜日", fontSize = 12.sp, color = orb.text,
                                        modifier = Modifier.padding(start = 6.dp))
                                }
                                FormLabel("開始日")
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    var v by remember { mutableStateOf("") }
                                    FormField(v, { v = it.filter(Char::isDigit) },
                                        hint = "D", modifier = Modifier.width(70.dp), bordered = false)
                                    Text("日", fontSize = 12.sp, color = orb.text,
                                        modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            if (freq == 4) {
                                FormLabel("開始月")
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    var v by remember { mutableStateOf("") }
                                    FormField(v, { v = it.filter(Char::isDigit) },
                                        hint = "M", modifier = Modifier.width(70.dp), bordered = false)
                                    Text("月", fontSize = 12.sp, color = orb.text,
                                        modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            Row(Modifier.padding(top = 8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    FormLabel("回数")
                                    var v by remember { mutableStateOf("") }
                                    FormField(v, { v = it.filter(Char::isDigit) },
                                        hint = "無制限", bordered = false)
                                }
                                Column(Modifier.weight(2f).padding(start = 8.dp)) {
                                    FormLabel("または期限")
                                    var v by remember { mutableStateOf("") }
                                    FormField(v, { v = it }, hint = "YYYY-MM-DD", bordered = false)
                                }
                            }
                            FormLabel("除外日")
                            var excl by remember { mutableStateOf("") }
                            FormField(excl, { excl = it }, hint = "YYYY-MM-DD, YYYY-MM-DD", bordered = false)
                            FormLabel("休日の扱い")
                            FormSpinner(
                                listOf("通常どおり", "休日なら次の平日", "休日なら前の平日"),
                                holiday, { holiday = it },
                            )
                        }
                    }
                }

                // 通知 (タスクでは非表示)
                if (!isTask) {
                    Column(Modifier.padding(top = 12.dp)) {
                        FormLabel("通知", icon = "bell")
                        val reminders = remember { mutableStateListOf(ReminderRow()) }
                        reminders.forEach { row ->
                            Row(
                                Modifier
                                    .padding(top = 6.dp)
                                    .fillMaxWidth()
                                    .fieldBorder()
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FormField(row.value, { row.value = it.filter(Char::isDigit) },
                                    modifier = Modifier.width(64.dp), bordered = false)
                                FormSpinner(
                                    listOf("分", "時間", "日"),
                                    row.unit, { row.unit = it },
                                    modifier = Modifier.padding(start = 6.dp).width(80.dp),
                                )
                                Text("前に通知", fontSize = 11.sp, color = orb.text,
                                    modifier = Modifier.weight(1f).padding(start = 6.dp))
                                FaButton("xmark", onClick = { reminders.remove(row) },
                                    boxSize = 36.dp, size = 14.sp)
                            }
                        }
                        if (reminders.size < 5) {
                            Row(
                                Modifier
                                    .padding(top = 6.dp)
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .fieldBorder()
                                    .clickable { reminders.add(ReminderRow()) },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Fa("plus", size = 10.sp)
                                Text("通知を追加", fontSize = 11.sp, color = orb.text,
                                    modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }

                // 候補日程
                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("候補日程", icon = "calendar")
                    val candidates = remember { mutableStateListOf<Boolean>() }
                    candidates.forEachIndexed { i, _ ->
                        Row(
                            Modifier.padding(top = 6.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Fa("calendar", Modifier.size(32.dp), size = 13.sp, color = orb.primary)
                            var s by remember { mutableStateOf("") }
                            var e by remember { mutableStateOf("") }
                            FormField(s, { s = formatDateDigits(it, 8) }, hint = "YYYY MM DD",
                                fontSize = 12, modifier = Modifier.weight(1f), bordered = false)
                            Text("〜", fontSize = 12.sp, color = orb.textLight,
                                modifier = Modifier.padding(horizontal = 3.dp))
                            FormField(e, { e = formatDateDigits(it, 8) }, hint = "YYYY MM DD",
                                fontSize = 12, modifier = Modifier.weight(1f), bordered = false)
                            FaButton("trash", onClick = { candidates.removeAt(i) },
                                boxSize = 32.dp, size = 13.sp, color = orb.textLight)
                        }
                    }
                    Text(
                        "候補を追加",
                        fontSize = 12.sp,
                        color = orb.primary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable { candidates.add(true) }
                            .padding(6.dp),
                    )
                }

                // アラーム
                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("アラーム", icon = "alarm-clock")
                    val alarms = remember { mutableStateListOf(AlarmRow()) }
                    alarms.forEach { row ->
                        Row(
                            Modifier
                                .padding(top = 6.dp)
                                .fillMaxWidth()
                                .fieldBorder()
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FormField(row.minutes, { row.minutes = it.filter(Char::isDigit) },
                                fontSize = 12, modifier = Modifier.width(56.dp), bordered = false)
                            Text("分前に", fontSize = 10.sp, color = orb.text,
                                modifier = Modifier.padding(horizontal = 4.dp))
                            FormSpinner(
                                listOf("音と振動", "音", "振動"),
                                row.mode, { row.mode = it },
                                modifier = Modifier.weight(1f),
                            )
                            Text("で鳴らす", fontSize = 10.sp, color = orb.text,
                                modifier = Modifier.padding(horizontal = 4.dp))
                            Checkbox(row.enabled, { row.enabled = it },
                                colors = CheckboxDefaults.colors(checkedColor = orb.primary))
                            FaButton("xmark", onClick = { alarms.remove(row) },
                                boxSize = 32.dp, size = 13.sp)
                        }
                    }
                    Row(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(36.dp)
                            .fieldBorder()
                            .clickable { alarms.add(AlarmRow()) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa("plus", size = 10.sp)
                        Text("アラームを追加", fontSize = 11.sp, color = orb.text,
                            modifier = Modifier.padding(start = 4.dp))
                    }
                    FormLabel("登録済みアラームの一覧は個人設定の \"アラーム\" から確認できます.")
                }

                // 写真アルバム
                Column(Modifier.padding(top = 12.dp)) {
                    FormLabel("写真アルバム", icon = "image")
                    Column(Modifier.fillMaxWidth().fieldBorder().padding(10.dp)) {
                        var photo by remember { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(photo, { photo = it },
                                colors = CheckboxDefaults.colors(checkedColor = orb.primary))
                            Text("保存時に写真アルバムを作成する", fontSize = 12.sp, color = orb.text)
                        }
                        FormLabel("この予定の写真をまとめるアルバムを Google フォトに作成します.")
                    }
                }
            }

            // アクション
            Row(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .height(42.dp)
                    .fieldBorder()
                    .clickable { savedToast = true },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Fa("file-circle-plus", size = 12.sp)
                Text("テンプレートとして保存", fontSize = 13.sp, color = orb.text,
                    modifier = Modifier.padding(start = 6.dp))
            }
            if (savedToast) {
                Text("テンプレートとして保存しました", fontSize = 12.sp, color = orb.textLight,
                    modifier = Modifier.padding(top = 4.dp))
            }
            Row(Modifier.padding(top = 10.dp)) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .fieldBorder()
                        .clickable(onClick = onBack),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("rotate-left", size = 12.sp)
                    Text("キャンセル", fontSize = 14.sp, color = orb.text,
                        modifier = Modifier.padding(start = 6.dp))
                }
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .primaryBg()
                        .clickable {
                            // 開始日が解釈できたときだけ保存. 終了 < 開始 は開始日に合わせる
                            val now = Calendar.getInstance()
                            val sd = parseDateDigits(digitsOf(startDate), now)
                            if (sd[0] >= 0) {
                                val ed = parseDateDigits(digitsOf(endDate), now, sd)
                                    .let { if (it[0] < 0) sd else it }
                                    .let { if (it[0] * 10000 + it[1] * 100 + it[2] < sd[0] * 10000 + sd[1] * 100 + sd[2]) sd else it }
                                val st = parseTimeDigits(digitsOf(startTime))
                                val et = parseTimeDigits(digitsOf(endTime))
                                vm.saveEvent(
                                    MockData.MockEvent(
                                        title = title.trim().ifEmpty { "(タイトルなし)" },
                                        sub = desc,
                                        color = colorOverride ?: MockData.calendars[selectedCal].color,
                                        start = Triple(sd[0], sd[1], sd[2]),
                                        end = Triple(ed[0], ed[1], ed[2]),
                                        allDay = allDay,
                                        startTime = if (st[0] >= 0) "%02d:%02d".format(st[0], st[1]) else "00:00",
                                        endTime = if (et[0] >= 0) "%02d:%02d".format(et[0], et[1]) else "00:00",
                                        id = editing?.id ?: 0,
                                        calIdx = selectedCal,
                                    ),
                                )
                            }
                            onBack()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("floppy-disk", size = 12.sp, color = orb.textOnPrimary)
                    Text(
                        if (mode == "edit") "更新する" else "保存",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = orb.textOnPrimary,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

private class ReminderRow {
    var value by mutableStateOf("10")
    var unit by mutableIntStateOf(0)
}

private class AlarmRow {
    var minutes by mutableStateOf("30")
    var mode by mutableIntStateOf(0)
    var enabled by mutableStateOf(true)
}

/** 場所/説明/タグ/ノートの「追加」ボタン → 入力欄に切替 */
@Composable
private fun AddField(
    addLabel: String,
    icon: String,
    shown: Boolean,
    onShow: () -> Unit,
    field: @Composable () -> Unit,
) {
    if (!shown) {
        Row(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(38.dp)
                .fieldBorder()
                .clickable(onClick = onShow)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Fa(icon, size = 10.sp, color = orb.text)
            Text(addLabel, fontSize = 11.sp, color = orb.text,
                modifier = Modifier.padding(start = 6.dp))
        }
    } else {
        Column(Modifier.padding(top = 6.dp)) {
            FormLabel(addLabel.removeSuffix("を追加").let {
                if (it == "ノート") "個人用ノート" else it
            }, icon = icon)
            field()
        }
    }
}

/** 日付/時刻の入力行 (📅 ボタン + YYYY MM DD + HH MM) */
@Composable
private fun DateTimeRow(
    label: String,
    date: String,
    onDate: (String) -> Unit,
    time: String,
    onTime: (String) -> Unit,
    timeEnabled: Boolean,
) {
    Row(Modifier.padding(top = 10.dp)) {
        Column(Modifier.weight(1f)) {
            FormLabel(label)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(40.dp).fieldBorder().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Fa("calendar", size = 12.sp) }
                FormField(date, onDate, hint = "YYYY MM DD", fontSize = 14,
                    modifier = Modifier.padding(start = 6.dp))
            }
        }
        Column(Modifier.padding(start = 8.dp)) {
            FormLabel("時間")
            FormField(time, onTime, hint = "HH MM", fontSize = 14,
                enabled = timeEnabled,
                modifier = Modifier.width(86.dp).then(
                    if (timeEnabled) Modifier else Modifier
                ))
        }
    }
}

/** 数字だけを残し桁数ごとに空白区切り (EventForm.vue の formatDateField/TimeField) */
fun formatDateDigits(raw: String, maxLen: Int): String {
    val digits = raw.filter(Char::isDigit).take(maxLen)
    return if (maxLen == 8) {
        when (digits.length) {
            8 -> "${digits.slice(0..3)} ${digits.slice(4..5)} ${digits.slice(6..7)}"
            6 -> "${digits.slice(0..1)} ${digits.slice(2..3)} ${digits.slice(4..5)}"
            4 -> "${digits.slice(0..1)} ${digits.slice(2..3)}"
            else -> digits
        }
    } else if (digits.length == 4) {
        "${digits.slice(0..1)} ${digits.slice(2..3)}"
    } else digits
}

private fun digitsOf(s: String) = s.filter(Char::isDigit)

/** 8/6/4/2 桁の日付入力を [y,m,d] に. 不正は -1 */
private fun parseDateDigits(digits: String, now: Calendar, start: IntArray? = null): IntArray =
    when (digits.length) {
        8 -> intArrayOf(
            digits.slice(0..3).toInt(),
            digits.slice(4..5).toInt(),
            digits.slice(6..7).toInt(),
        )
        6 -> intArrayOf(
            digits.slice(0..1).toInt() + 2000,
            digits.slice(2..3).toInt(),
            digits.slice(4..5).toInt(),
        )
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

private fun parseTimeDigits(digits: String): IntArray =
    when (digits.length) {
        4 -> intArrayOf(digits.slice(0..1).toInt(), digits.slice(2..3).toInt())
        2 -> intArrayOf(digits.toInt(), 0)
        else -> intArrayOf(-1, -1)
    }

/** dateTimeCalculator の簡易版. 開始/終了の表示文字列ペア */
private fun calcResult(
    allDay: Boolean,
    startDate: String,
    endDate: String,
    startTime: String,
    endTime: String,
): Pair<String, String> {
    val now = Calendar.getInstance()
    val sd = parseDateDigits(digitsOf(startDate), now)
    val ed = parseDateDigits(digitsOf(endDate), now, sd)
    val st = parseTimeDigits(digitsOf(startTime))
    val et = parseTimeDigits(digitsOf(endTime))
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
    return fmt(sd[0], sd[1], sd[2], if (allDay) 0 else st[0], if (allDay) 0 else st[1], true) to
        fmt(ed[0], ed[1], ed[2], if (allDay) 23 else et[0], if (allDay) 59 else et[1], false)
}

// ---------- テンプレート ----------

@Composable
fun TemplateListScreen(onBack: () -> Unit) {
    ScreenFrame(title = "テンプレート", onBack = onBack) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Fa("note-sticky", Modifier.size(64.dp), size = 40.sp, color = orb.textLight)
            Text("テンプレートがありません", fontSize = 15.sp, color = orb.textLight,
                modifier = Modifier.padding(top = 8.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(52.dp)
                .primaryBg(),
            contentAlignment = Alignment.Center,
        ) {
            Text("新しいテンプレートを作成", fontSize = 15.sp, color = orb.textOnPrimary)
        }
    }
}

// ---------- イベント検索 ----------

@Composable
fun EventSearchScreen(onBack: () -> Unit) {
    ScreenFrame(title = "イベント検索", onBack = onBack) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 10.dp)
                .height(52.dp)
                .fieldBg()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Fa("magnifying-glass", Modifier.size(18.dp), size = 14.sp)
            var q by remember { mutableStateOf("") }
            BasicTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.weight(1f).padding(start = 10.dp),
                textStyle = TextStyle(fontSize = 15.sp, color = orb.text),
                decorationBox = { inner ->
                    Box {
                        if (q.isEmpty()) Text("キーワードで検索", fontSize = 15.sp, color = orb.textLight)
                        inner()
                    }
                },
            )
        }
        Text("検索キーワードを入力してください", fontSize = 13.sp, color = orb.textLight,
            modifier = Modifier.padding(16.dp))
    }
}

// ---------- カレンダー系 ----------

private val CAL_COLORS = listOf(
    0xFFEF5350, 0xFFE8A0B4, 0xFF7FCDCD, 0xFF9C6B57,
    0xFF3FA45B, 0xFF5B8DEF, 0xFFFFB74D,
).map { Color(it.toInt()) }

@Composable
private fun ColorChips() {
    Row(Modifier.padding(top = 16.dp)) {
        CAL_COLORS.forEach { c ->
            Box(Modifier.padding(end = 10.dp).colorDot(24.dp, c))
        }
    }
}

@Composable
fun CalendarDetailScreen(onBack: () -> Unit) {
    ScreenFrame(title = "カレンダーの詳細", onBack = onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.colorDot(20.dp, Color(0xFF7FCDCD)))
                var name by remember { mutableStateOf("メインカレンダー") }
                BasicTextField(
                    value = name, onValueChange = { name = it },
                    textStyle = TextStyle(fontSize = 18.sp, color = orb.text),
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
            }
            ColorChips()
            Column(Modifier.padding(top = 10.dp)) {
                listOf("説明", "タイムゾーン", "デフォルトの公開範囲").forEach {
                    FieldRow(it, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Fa("bell", Modifier.size(16.dp), size = 13.sp)
                Text("予定のアラートをオーバーライド", fontSize = 14.sp, color = orb.text,
                    modifier = Modifier.weight(1f).padding(start = 10.dp))
                Fa("chevron-right", Modifier.size(18.dp), size = 13.sp)
            }
            Column(Modifier.padding(top = 12.dp).cardBg().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("共有中のメンバー 2人", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        color = orb.text, modifier = Modifier.weight(1f))
                    Fa("chevron-down", Modifier.size(18.dp), size = 13.sp)
                }
            }
        }
    }
}

@Composable
fun SharingConfigScreen(onBack: () -> Unit) {
    ScreenFrame(title = "共有設定", onBack = onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            FieldRow("公開範囲", icon = "chevron-down")
            FieldRow("相手に表示する項目", modifier = Modifier.padding(top = 6.dp), icon = "chevron-down")
            Column(Modifier.padding(top = 8.dp)) {
                listOf("user@example.com  編集可", "team@example.com  閲覧のみ").forEach { m ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(56.dp)
                            .fieldBg()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(m, fontSize = 15.sp, color = orb.text, modifier = Modifier.weight(1f))
                        Fa("xmark", size = 15.sp, modifier = Modifier.padding(end = 2.dp))
                    }
                }
            }
            Row(
                Modifier.padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("メンバーを追加", fontSize = 13.sp, color = orb.textLight,
                    modifier = Modifier.weight(1f))
                Box(
                    Modifier.primaryBg().height(40.dp).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("招待を送信", fontSize = 13.sp, color = orb.textOnPrimary) }
            }
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .fieldBg()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                var mail by remember { mutableStateOf("") }
                BasicTextField(
                    value = mail, onValueChange = { mail = it },
                    textStyle = TextStyle(fontSize = 14.sp, color = orb.text),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (mail.isEmpty()) Text("メールアドレスを入力", fontSize = 14.sp, color = orb.textLight)
                            inner()
                        }
                    },
                )
            }
            Text("招待メールの文言を変更", fontSize = 14.sp, color = orb.accentBlue,
                modifier = Modifier.padding(top = 16.dp))
            Text(
                "注意: 共有先のGoogleアカウントのカレンダー共有権限が有効である必要があります.",
                fontSize = 12.sp, color = orb.textLight,
                modifier = Modifier.padding(top = 14.dp),
            )
            Box(
                Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth()
                    .height(44.dp)
                    .fieldBg(),
                contentAlignment = Alignment.Center,
            ) { Text("共有をすべて解除", fontSize = 14.sp, color = orb.sunday) }
        }
    }
}

@Composable
fun ShareManageScreen(onBack: () -> Unit) {
    ScreenFrame(title = "期間指定の共有", onBack = onBack) {
        Column(Modifier.fillMaxSize()) {
            FieldRow("対象カレンダー",
                modifier = Modifier.padding(horizontal = 12.dp).padding(top = 10.dp),
                icon = "chevron-down")
            Row(Modifier.padding(top = 12.dp).padding(horizontal = 12.dp)) {
                listOf("2026/12/25", "2026/12/31").forEachIndexed { i, d ->
                    if (i > 0) Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.weight(1f).height(56.dp).fieldBg().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(d, fontSize = 14.sp, color = orb.text, modifier = Modifier.weight(1f))
                        Fa("calendar-days", size = 14.sp)
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .primaryBg(),
                contentAlignment = Alignment.Center,
            ) {
                Text("共有リンクを生成", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = orb.textOnPrimary)
            }
            Column(Modifier.padding(horizontal = 12.dp).cardBg().padding(12.dp)) {
                Text("発行済みリンク", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = orb.text)
            }
        }
    }
}

@Composable
fun CalendarCreatorScreen(onBack: () -> Unit) {
    ScreenFrame(title = "カレンダーを作成", onBack = onBack) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.colorDot(20.dp, Color(0xFF7FCDCD)))
                var name by remember { mutableStateOf("") }
                BasicTextField(
                    value = name, onValueChange = { name = it },
                    textStyle = TextStyle(fontSize = 18.sp, color = orb.text),
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) Text("新しいカレンダー名", fontSize = 18.sp, color = orb.textLight)
                            inner()
                        }
                    },
                )
            }
            Row(Modifier.padding(horizontal = 16.dp)) { ColorChips() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .primaryBg()
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text("作 成", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = orb.textOnPrimary)
            }
        }
    }
}

@Composable
fun CalendarAdderScreen(onBack: () -> Unit) {
    ScreenFrame(title = "他のカレンダーを追加", onBack = onBack) {
        Column(Modifier.padding(top = 12.dp).padding(horizontal = 12.dp)) {
            listOf(
                Triple("google", "Google カレンダー", FaIcons.Style.BRANDS),
                Triple("microsoft", "Outlook / Microsoft", FaIcons.Style.BRANDS),
                Triple("link", "URL で追加 (iCal)", FaIcons.Style.SOLID),
            ).forEach { (icon, label, style) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(56.dp)
                        .fieldBg()
                        .clickable {}
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, fontSize = 15.sp, color = orb.text, modifier = Modifier.weight(1f))
                    Fa(icon, size = 15.sp, style = style, modifier = Modifier.padding(end = 2.dp))
                }
            }
        }
    }
}

// ---------- アラーム一覧 ----------

@Composable
fun SetAlarmsScreen(onBack: () -> Unit) {
    ScreenFrame(title = "アラーム一覧", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            MockData.alarms.forEach { (title, detail, _) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .fieldBg()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("square-check", Modifier.size(22.dp), size = 19.sp, color = orb.primary)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(title, fontSize = 13.sp, color = orb.text)
                        Text(detail, fontSize = 11.sp, color = orb.textLight)
                    }
                }
            }
        }
    }
}

// ---------- 個人設定 ----------

private data class ConfigSection(val icon: String, val title: String, val body: List<Pair<String, String>>)

@Composable
fun ConfigScreen(vm: MainViewModel, onBack: () -> Unit, onNav: (Route) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val sections = remember {
        listOf(
            ConfigSection("sliders", "アラーム", listOf("link" to "アラームを管理", "clock" to "デフォルトのアラート: 10分前 音")),
            ConfigSection("eye", "表示", listOf("palette" to "テーマ", "globe" to "言語", "calendar-days" to "週の開始曜日", "layer-group" to "セルのイベント最大表示数")),
            ConfigSection("calendar-days", "カレンダー", listOf("square-check" to "週末を表示", "square-check" to "祝日を表示")),
            ConfigSection("image", "写真共有", listOf("link" to "アルバム連携")),
            ConfigSection("users", "連絡先連携", listOf("link" to "連絡先を接続")),
            ConfigSection("microsoft", "Teams 連携", listOf("link" to "Teams を接続")),
            ConfigSection("cloud", "天気", listOf("location-dot" to "地域設定")),
            ConfigSection("arrows-rotate", "クラウド同期", listOf("rotate" to "同期間隔")),
            ConfigSection("robot", "解析モデル", listOf("gear" to "モデル設定")),
            ConfigSection("bell", "通知設定", listOf("clock" to "通知タイミング")),
            ConfigSection("rotate", "同期設定", listOf("arrows-rotate" to "同期設定を開く")),
            ConfigSection("database", "データ管理", listOf("trash" to "キャッシュを削除")),
        )
    }
    var openIdx by remember { mutableIntStateOf(0) }
    ScreenFrame(title = "個人設定", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            sections.forEachIndexed { i, sec ->
                val open = openIdx == i
                Column(Modifier.padding(top = 8.dp).cardBg().padding(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { openIdx = if (open) -1 else i },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa(sec.icon, Modifier.size(20.dp), size = 15.sp)
                        Text(sec.title, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            color = orb.text, modifier = Modifier.weight(1f).padding(start = 10.dp))
                        Fa(if (open) "chevron-up" else "chevron-down",
                            Modifier.size(18.dp), size = 13.sp)
                    }
                    if (open) {
                        Column(Modifier.padding(top = 10.dp)) {
                            sec.body.forEach { (icon, label) ->
                                if (label == "セルのイベント最大表示数") {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Fa(icon, Modifier.size(18.dp), size = 13.sp)
                                        Text(label, fontSize = 14.sp, color = orb.text,
                                            modifier = Modifier.weight(1f).padding(start = 10.dp))
                                        FaButton("minus", onClick = { vm.setMaxBars(ui.maxBars - 1) },
                                            boxSize = 30.dp, size = 12.sp)
                                        Text("${ui.maxBars}件", fontSize = 14.sp, color = orb.text,
                                            modifier = Modifier.padding(horizontal = 10.dp))
                                        FaButton("plus", onClick = { vm.setMaxBars(ui.maxBars + 1) },
                                            boxSize = 30.dp, size = 12.sp)
                                    }
                                } else {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (label == "アラームを管理") {
                                                Modifier.clickable { onNav(Route.SetAlarms) }
                                            } else Modifier,
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Fa(icon, Modifier.size(18.dp), size = 13.sp)
                                    Text(
                                        label,
                                        fontSize = 14.sp,
                                        color = if (label == "アラームを管理") orb.accentBlue else orb.text,
                                        modifier = Modifier.padding(start = 10.dp),
                                    )
                                }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
