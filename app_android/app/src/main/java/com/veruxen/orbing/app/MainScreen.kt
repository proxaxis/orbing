package com.veruxen.orbing.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlin.math.abs

// ---------- メイン画面 ----------

data class MenuEntry(val icon: String, val label: String, val action: () -> Unit)
data class MenuSpec(val items: List<MenuEntry>, val pos: Offset?)

@Composable
fun MainScreen(vm: MainViewModel, onNav: (Route) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<MenuSpec?>(null) }

    // 戻るキー: メニュー > ドロワー > ペイン の順に閉じる (最後に宣言したものが優先)
    BackHandler(enabled = ui.quickOpen || ui.paneOpen) {
        if (ui.quickOpen) vm.closeQuick() else vm.collapsePane()
    }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = menu != null) { menu = null }

    fun showMenu(items: List<MenuEntry>, pos: Offset? = null) {
        menu = MenuSpec(items, pos)
    }

    val dayContextMenu: (Offset?) -> Unit = { pos ->
        showMenu(listOf(
            MenuEntry("pencil", "予定を作成") { onNav(Route.EventForm("create")) },
            MenuEntry("list-check", "タスクを作成") { onNav(Route.EventForm("task")) },
            MenuEntry("note-sticky", "テンプレートで作成") { onNav(Route.Templates) },
            MenuEntry("calendar-day",
                if (vm.selIsCustomHoliday()) "カスタム休日を解除" else "カスタム休日に設定") {
                vm.toggleCustomHoliday()
            },
        ), pos)
    }

    fun viewMenu() {
        showMenu(listOf(
            MenuEntry("magnifying-glass", "イベント検索") { onNav(Route.Search) },
            MenuEntry("wand-magic-sparkles", "自然言語で予定登録") { vm.openQuick() },
            MenuEntry("gear", "個人設定") { onNav(Route.Config) },
        ))
    }

    // ペインが占める下端の高さ (FAB の追従とビュー領域の押し上げに使う)
    val dockH = when {
        ui.quickOpen -> ui.quickH
        ui.paneOpen -> ui.paneH
        else -> 0
    }

    // メニューはドロワーより手前に出すためドロワー外の最上位 Box に配置する
    Box(Modifier.fillMaxSize()) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        // グリッドの右スワイプ (前月移動) と誤認しないよう, 開いている時だけスワイプを有効化
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = orb.bg,
                modifier = Modifier.width(300.dp),
            ) {
                DrawerContent(
                    ui = ui, vm = vm,
                    onNav = onNav,
                    showMenu = ::showMenu,
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize().background(orb.bg)) {
            Column(Modifier.fillMaxSize()) {
                // ツールバー
                Row(
                    Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaButton("bars", onClick = { scope.launch { drawerState.open() } })
                    Row(
                        Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${ui.month}月",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = orb.text,
                            )
                            Text(
                                text = "${ui.year}年",
                                fontSize = 11.sp,
                                color = orb.text,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                    FaButton("rotate-left", onClick = { vm.goToday() })
                    FaButton("ellipsis-vertical", onClick = ::viewMenu)
                }

                // ビュー領域. ペインはオーバーレイなので下端は押し上げない
                // (ドラッグ毎にグリッド全体がリレイアウトされてちらつくため)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    MonthView(vm, ui, prefs, dockH, events, dayContextMenu)
                }

                Spacer(Modifier.height(8.dp))
            }

            // FAB (自然言語予定登録). 個人設定で左右を切り替えられる
            Box(
                Modifier
                    .align(if (prefs.fabLeft) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(
                        start = if (prefs.fabLeft) 16.dp else 0.dp,
                        end = if (prefs.fabLeft) 0.dp else 16.dp,
                        bottom = (if (dockH > 0) dockH + 12 else 16).dp,
                    )
                    .size(56.dp)
                    .background(orb.primary, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = androidx.compose.material3.ripple(),
                    ) { vm.openQuick() },
                contentAlignment = Alignment.Center,
            ) {
                Fa("wand-magic-sparkles", size = 20.sp, color = orb.textOnPrimary)
            }

            // 日付ペイン
            if (ui.paneOpen) {
                DatePane(vm, ui, events, onMenu = dayContextMenu, onNav = onNav,
                    onCardMenu = { e, pos ->
                        showMenu(listOf(
                            MenuEntry("pencil", "予定を編集") { onNav(Route.EventForm("edit", e.eventId)) },
                            MenuEntry("copy", "複製") { vm.duplicateEvent(e.eventId) },
                            MenuEntry("trash", "削除") { vm.deleteEvent(e.eventId) },
                        ), pos)
                    })
            }

            // 自然言語登録ペイン
            if (ui.quickOpen) {
                QuickPane(vm, ui)
            }
        }
    }

    // メニューオーバーレイ (ドロワーのメニューでも sheet の上に描画される)
    menu?.let { spec -> MenuOverlay(spec) { menu = null } }
    }
}

// ---------- メニューオーバーレイ ----------

@Composable
private fun MenuOverlay(spec: MenuSpec, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(orb.overlay)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        var panelSize by remember { mutableStateOf(IntSize.Zero) }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val maxX = constraints.maxWidth - panelSize.width - with(density) { 10.dp.roundToPx() }
            val maxY = constraints.maxHeight - panelSize.height - with(density) { 10.dp.roundToPx() }
            val px = with(density) { 10.dp.roundToPx() }
            val x = (spec.pos?.x?.toInt() ?: maxX).coerceIn(px, maxX.coerceAtLeast(px))
            val y = (spec.pos?.y?.toInt() ?: with(density) { 48.dp.roundToPx() })
                .coerceIn(px, maxY.coerceAtLeast(px))
            Column(
                Modifier
                    .offset { IntOffset(x, y) }
                    .onSizeChanged { panelSize = it }
                    .width(238.dp)
                    .background(orb.bg, RoundedCornerShape(10.dp))
                    .padding(4.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {},
            ) {
                spec.items.forEachIndexed { i, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { onDismiss(); item.action() }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa(item.icon, Modifier.size(20.dp), size = 16.sp)
                        Text(item.label, fontSize = 15.sp, color = orb.text,
                            modifier = Modifier.padding(start = 14.dp))
                    }
                    if (i < spec.items.size - 1) {
                        HorizontalDivider(
                            color = orb.divider,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------- 月ビュー ----------

// セル内メトリクス: バーは固定高, セル高は "ヘッダー + バー x 最大表示数" で決まる
private val DAY_HEADER_H = 19.dp
private val BAR_PITCH = 11.5.dp   // バー高 9.5dp + 上下 1dp ずつ

@Composable
private fun MonthView(
    vm: MainViewModel,
    ui: MainViewModel.UiState,
    prefs: UserPrefs,
    dockH: Int,
    events: List<MockData.MockEvent>,
    onContextMenu: (Offset?) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        WeekdayHeader(prefs)
        // セル高は "日付ヘッダー + 最大表示数本分のバー" (バー高は固定).
        // 使える高さ = 領域 - ペイン被り分. 余裕があれば行を均等に引き延ばし,
        // ない時は最小セル高を保ってスクロール (セル高 FIXED なら常に最小セル高)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val firstDow = prefs.firstDayOfWeek
            val weekCount = remember(ui.year, ui.month, firstDow) { MockData.weeksOf(ui.year, ui.month, firstDow).size }
            // events の変化でグリッドのバーも再計算させる (remember キーに含める)
            val availH = (maxHeight - dockH.dp).coerceAtLeast(0.dp)
            val minRowH = DAY_HEADER_H + BAR_PITCH * ui.maxBars
            val rowH = if (prefs.cellHeightMode == "FIXED") minRowH else maxOf(availH / weekCount, minRowH)
            // 行が引き延ばされた分だけバーを詰め込む (少なくとも maxBars 本)
            val visibleBars = ((rowH - DAY_HEADER_H) / BAR_PITCH).toInt()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // 月送りは横スライドで遷移
            AnimatedContent(
                targetState = ui.year to ui.month,
                transitionSpec = {
                    val fwd = targetState.first * 12 + targetState.second >
                        initialState.first * 12 + initialState.second
                    val spec = tween<IntOffset>(220)
                    (slideInHorizontally(spec) { if (fwd) it else -it } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(spec) { if (fwd) -it else it } + fadeOut(tween(220))
                        )
                },
                label = "monthGrid",
                modifier = Modifier.fillMaxWidth(),
            ) { (y, m) ->
                val weeks = remember(y, m, events, firstDow) { MockData.weeksOf(y, m, firstDow) }
                var gridSize by remember { mutableStateOf(IntSize.Zero) }
                var gridBounds by remember { mutableStateOf(Rect.Zero) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { gridSize = it }
                        .onGloballyPositioned { gridBounds = it.boundsInRoot() }
                        .monthGestures(
                            rows = weeks.size,
                            size = { gridSize },
                            rootPos = { gridBounds.topLeft },
                            onTap = { idx ->
                                vm.select(idx)
                                vm.openPaneForSelection()
                            },
                            onRange = { range -> vm.selectRange(range.first, range.last) },
                            onSwipe = { dir -> vm.shiftMonth(dir) },
                            onMenu = { local -> onContextMenu(gridBounds.topLeft + local) },
                        ),
                ) {
                    weeks.forEachIndexed { wi, week ->
                        Row(Modifier.fillMaxWidth().height(rowH)) {
                            week.forEachIndexed { col, day ->
                                val idx = wi * 7 + col
                                val (cy, cm) = cellMonth(y, m, wi, day.off)
                                DayCell(
                                    day = day,
                                    col = col,
                                    prefs = prefs,
                                    selected = if (y == ui.year && m == ui.month) {
                                        ui.sel?.contains(idx) == true
                                    } else false,
                                    weather = MockData.weatherFor(cy, cm, day.num)?.icon,
                                    maxBars = visibleBars,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
            // ペインの下に隠れる分をスクロールで見られるよう底上げ
            Spacer(Modifier.height(dockH.dp))
        }
        }
    }
}

/** 月外セルが属する年月を解決する */
private fun cellMonth(year: Int, month: Int, wi: Int, off: Boolean): Pair<Int, Int> = when {
    off && wi == 0 -> if (month == 1) year - 1 to 12 else year to month - 1
    off -> if (month == 12) year + 1 to 1 else year to month + 1
    else -> year to month
}

@Composable
private fun WeekdayHeader(prefs: UserPrefs) {
    Row(Modifier.fillMaxWidth().height(32.dp)) {
        // 週の開始曜日でラベルと曜日を回転させる
        (0..6).forEach { i ->
            val dow = (i + prefs.firstDayOfWeek) % 7
            Text(
                text = prefs.weekdayLabels.getOrElse(dow) { "日月火水木金土"[dow].toString() },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (dow in prefs.weekendDays) Color(prefs.weekendColor) else orb.text,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DayCell(
    day: MockData.Day,
    col: Int,
    prefs: UserPrefs,
    selected: Boolean,
    weather: String?,
    maxBars: Int,
    modifier: Modifier = Modifier,
) {
    val bgMod = when {
        selected && !day.off -> Modifier.selCellBg()
        day.off -> Modifier.background(orb.panel)
        day.today -> Modifier.background(orb.todayCell)
        else -> Modifier
    }
    Box(
        modifier
            .fillMaxHeight()
            .then(bgMod),
    ) {
        Column(Modifier.padding(top = 1.dp)) {
        Box(Modifier.fillMaxWidth()) {
            val todaySelected = day.today && selected && !day.off
            // セルの実曜日 (週開始曜日で列がずれるため col から換算する)
            val dow = (col + prefs.firstDayOfWeek) % 7
            val (yy, mm, dd) = day.ymd
            val ymdKey = "%04d-%02d-%02d".format(yy, mm, dd)
            Text(
                text = day.num.toString(),
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    todaySelected -> orb.textOnPrimary
                    ymdKey in prefs.customHolidays -> Color(prefs.customHolidayColor)
                    MockData.isHoliday(yy, mm, dd) -> Color(prefs.holidayColor)
                    dow in prefs.weekendDays -> Color(prefs.weekendColor)
                    day.today -> orb.todayNum
                    else -> orb.text
                },
                modifier = Modifier
                    // 今日選択時だけ丸背景を出す. padding は常時掛ける (選択時に数字位置がずれないよう)
                    .then(if (todaySelected) Modifier.background(orb.todayNum, CircleShape) else Modifier)
                    .padding(horizontal = 1.dp),
            )
            if (weather != null) {
                // matchParentSize でヘッダー高さがアイコンに左右されないようにする
                // (アイコンのあるセルだけバーが数px下にずれるのを防ぐ)
                Box(Modifier.matchParentSize()) {
                    Fa(
                        weather,
                        Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 2.dp),
                        size = 9.sp,
                        color = orb.textLight,
                        lineHeight = 12.sp,
                    )
                }
            }
        }
        // バー領域: バー高は常に固定. セルが引き延ばされても余剰はバー下に残る
        Column(Modifier.fillMaxWidth().padding(top = 3.dp)) {
            day.bars.take(maxBars).forEach { bar ->
                // 続く側はセル端まで伸ばし角丸をなくして隣のバーと繋げる
                val shape = when {
                    bar.contL && bar.contR -> RectangleShape
                    bar.contL -> RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)
                    bar.contR -> RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp)
                    else -> RoundedCornerShape(2.dp)
                }
                // バースタイル: 終日/時間指定でそれぞれ FILL(塗り) / DOT(ドット+文字)
                val dotStyle = if (bar.timed) prefs.timedBarStyle == "DOT" else prefs.allDayBarStyle == "DOT"
                if (dotStyle) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 1.dp, start = 3.dp, end = 2.dp)
                            .height(BAR_PITCH - 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(5.dp).background(Color(bar.color), CircleShape))
                        BarLabel(bar.label, bar.showLabel, orb.text, Modifier.padding(start = 2.dp))
                    }
                } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            top = 1.dp,
                            start = if (bar.contL) 0.dp else 3.dp,
                            end = if (bar.contR) 0.dp else 2.dp,
                        )
                        .height(BAR_PITCH - 2.dp)
                        .background(Color(bar.color), shape)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    // 帯の途中セグメントはラベルを描かない (高さを揃えるため透明文字で残す)
                    BarLabel(bar.label, bar.showLabel, Color.White)
                }
                }
            }
        }
        }
        // 表示しきれない分はセル右下の三角内に +N で重ねる
        if (day.bars.size > maxBars) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(28.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                val triColor = orb.primary
                Canvas(Modifier.matchParentSize()) {
                    val p = Path().apply {
                        moveTo(0f, size.height)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(p, triColor)
                }
                Text(
                    text = "+${day.bars.size - maxBars}",
                    fontSize = 9.sp,
                    color = orb.textOnPrimary,
                    modifier = Modifier.padding(end = 2.dp, bottom = 1.dp),
                )
            }
        }
    }
}

/** ラベルを「絵文字グラフェム」と「それ以外」のランに分割する.
 *  絵文字はバー高に合わせて別描画するため, タイトル内に直接絵文字が入っていても同じく縮小される */
private fun barSegments(s: String): List<Pair<String, Boolean>> {
    val segs = mutableListOf<Pair<StringBuilder, Boolean>>()
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        if (cp >= 0x1F000) {
            segs += StringBuilder().appendCodePoint(cp) to true
        } else if ((cp == 0xFE0F || cp == 0x200D) && segs.isNotEmpty() && segs.last().second) {
            // 異体字セレクタや ZWJ は直前の絵文字に連結する
            segs.last().first.appendCodePoint(cp)
        } else {
            if (segs.isEmpty() || segs.last().second) segs += StringBuilder() to false
            segs.last().first.appendCodePoint(cp)
        }
        i += Character.charCount(cp)
    }
    return segs.map { it.first.toString() to it.second }
}

/** バー内ラベル. 絵文字はバー高のボックスに縮小描画し, テキストは通常サイズで描く */
@Composable
private fun BarLabel(label: String, showLabel: Boolean, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        barSegments(label).forEach { (seg, isEmoji) ->
            if (isEmoji) {
                BarEmoji(seg, showLabel)
            } else {
                Text(
                    text = seg,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    color = if (showLabel) color else Color.Transparent,
                    maxLines = 1,
                )
            }
        }
    }
}

/** バー内の絵文字アイコン. 絵文字グリフはフォントの lineHeight を超えて描かれるため,
 *  バー高 (BAR_PITCH - 2dp) のボックスに収めて scale で縮小する */
@Composable
private fun BarEmoji(icon: String, showLabel: Boolean) {
    Box(
        Modifier.size(BAR_PITCH - 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = 9.sp,
            lineHeight = 9.sp,
            color = if (showLabel) Color.Unspecified else Color.Transparent,
            maxLines = 1,
            modifier = Modifier.scale(0.6f),
        )
    }
}

// ---------- 月グリッドのジェスチャー ----------

/**
 * タップ=選択, 500ms 静止長押し=メニュー, 長押し後ドラッグ=範囲選択,
 * 即横ドラッグ=月移動, 即縦ドラッグ=親スクロールに委譲 (消費しない).
 */
private fun Modifier.monthGestures(
    rows: Int,
    size: () -> IntSize,
    rootPos: () -> Offset,
    onTap: (idx: Int) -> Unit,
    onRange: (IntRange) -> Unit,
    onSwipe: (dir: Int) -> Unit,
    onMenu: (local: Offset) -> Unit,
): Modifier = pointerInput(rows) {
    val slop = viewConfiguration.touchSlop

    fun cellOf(p: Offset): Int {
        val s = size()
        if (s.width == 0 || s.height == 0) return 0
        val r = (p.y / (s.height / rows.toFloat())).toInt().coerceIn(0, rows - 1)
        val c = (p.x / (s.width / 7f)).toInt().coerceIn(0, 6)
        return r * 7 + c
    }

    awaitEachGesture {
        val down = awaitFirstDown()
        val startIdx = cellOf(down.position)
        var longPressed = false
        var ranged = false

        // 500ms 静止待ち: スロップ超過で方向決定, タイムアウトで長押し成立
        val dir = withTimeoutOrNull(500L) {
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull "up"
                if (ch.changedToUp()) return@withTimeoutOrNull "up"
                if (ch.isConsumed) return@withTimeoutOrNull "steal"
                val dx = ch.position.x - down.position.x
                val dy = ch.position.y - down.position.y
                if (abs(dx) > slop || abs(dy) > slop) {
                    return@withTimeoutOrNull if (abs(dx) > abs(dy)) "h" else "v"
                }
            }
            @Suppress("UNREACHABLE_CODE") ""
        }

        when (dir) {
            "up" -> onTap(startIdx)
            "h" -> {
                // 横スワイプ → 月移動
                var last = down.position
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    last = ch.position
                    if (ch.changedToUp()) break
                    ch.consume()
                }
                val dx = last.x - down.position.x
                val dy = last.y - down.position.y
                if (abs(dx) > size().width * 0.3f && abs(dx) > 2 * abs(dy)) {
                    onSwipe(if (dx < 0) 1 else -1)
                }
            }
            null -> {
                // 長押し成立: 離したらメニュー, ドラッグしたら範囲選択+メニュー
                longPressed = true
                var menuPos = down.position
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    val dx = ch.position.x - down.position.x
                    val dy = ch.position.y - down.position.y
                    if (!ranged && (abs(dx) > slop || abs(dy) > slop)) ranged = true
                    if (ranged) {
                        val cur = cellOf(ch.position)
                        onRange(minOf(startIdx, cur)..maxOf(startIdx, cur))
                        ch.consume()
                    }
                    menuPos = ch.position
                    if (ch.changedToUp()) break
                }
                onMenu(menuPos)
            }
            // "v"/"steal" は消費せず親スクロールに委譲
        }
    }
}


// ---------- 日付ペイン ----------

@Composable
private fun DatePane(
    vm: MainViewModel,
    ui: MainViewModel.UiState,
    events: List<MockData.MockEvent>,
    onMenu: (Offset?) -> Unit,
    onCardMenu: (MockData.PaneEvent, Offset) -> Unit,
    onNav: (Route) -> Unit,
) {
    var paneBounds by remember { mutableStateOf(Rect.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxHdp = with(density) { constraints.maxHeight.toDp().value }.toInt()
        val clampH = (maxHdp * 0.85f).toInt()

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(ui.paneH.dp.coerceAtMost(clampH.dp))
                .background(orb.bg)
                .padding(bottom = 8.dp)
                .onGloballyPositioned { paneBounds = it.boundsInRoot() },
        ) {
            // ハンドル + タイトル (ドラッグ拡縮, タップで半分/既定, 長押しでメニュー)
            Column(
                Modifier
                    .fillMaxWidth()
                    .paneGestures(
                        currentH = { vm.ui.value.paneH },
                        onDrag = { h -> vm.setPaneH(h, clampH) },
                        onDragEnd = { vm.settlePane() },
                        onTap = { vm.tapPane(maxHdp) },
                        onLongPress = { local -> onMenu(paneBounds.topLeft + local) },
                    ),
            ) {
                Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 4.dp).background(orb.panel, RoundedCornerShape(2.dp)))
                }
                Box(Modifier.fillMaxWidth().height(44.dp)) {
                    PaneTitle(vm, ui, events)
                    // 最小化 (タイトル帯のみ) の時は閉じる先がないのでバツを出さない
                    if (ui.paneBodyVisible) {
                        FaButton(
                            "xmark",
                            onClick = { vm.collapsePane() },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 8.dp)
                                .size(36.dp),
                            boxSize = 36.dp,
                            size = 14.sp,
                        )
                    }
                }
            }

            // 天気行 (単日選択時のみ)
            if (ui.paneBodyVisible) {
                val sel = ui.sel
                val weather = if (sel != null && sel.first == sel.last) {
                    val (y, m, d) = vm.dateOf(sel.first)
                    MockData.weatherFor(y, m, d)
                } else null
                if (weather != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa(weather.icon, size = 12.sp, color = orb.textLight)
                        Text(
                            "${weather.text} - ${weather.max}°/${weather.min}°",
                            fontSize = 11.sp,
                            color = orb.textLight,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }

            // 予定カード一覧
            if (ui.paneBodyVisible) {
                val cards = remember(ui.sel, ui.year, ui.month, events) { paneEvents(vm, ui) }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                ) {
                    cards.forEach { e ->
                        EventCard(e,
                            onClick = { onNav(Route.EventDetail(e.eventId)) },
                            onMenu = { pos -> onCardMenu(e, pos) })
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneTitle(vm: MainViewModel, ui: MainViewModel.UiState, events: List<MockData.MockEvent>) {
    val sel = ui.sel
    if (sel == null) {
        Text("", Modifier.fillMaxSize())
        return
    }
    val wdays = "日月火水木金土"
    val (sy, sm, sd) = vm.dateOf(sel.first)
    val (ey, em, ed) = vm.dateOf(sel.last)
    val cards = remember(sel, ui.year, ui.month, events) { paneEvents(vm, ui) }
    val dateText = if (sel.first == sel.last) {
        "${sy}年 ${sm}月 ${sd}日 (${wdays[sel.first % 7]})"
    } else if (sy == ey && sm == em) {
        "${sm}月 ${sd}日 (${wdays[sel.first % 7]}) - ${ed}日 (${wdays[sel.last % 7]})"
    } else {
        "${sm}月 ${sd}日 (${wdays[sel.first % 7]}) - ${em}月 ${ed}日 (${wdays[sel.last % 7]})"
    }
    val text = buildAnnotatedString {
        append("$dateText  ")
        withStyle(SpanStyle(fontSize = 12.sp)) { append("${cards.size}件") }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = orb.text)
    }
}

private fun paneEvents(vm: MainViewModel, ui: MainViewModel.UiState): List<MockData.PaneEvent> {
    val sel = ui.sel ?: return emptyList()
    return sel.flatMap { i ->
        val (y, m, d) = vm.dateOf(i)
        MockData.eventsFor(y, m, d)
    // 複数日イベントを選択範囲で展開した分を畳む (同一イベント=同一 id+タイトル).
    // 複製された同名の別イベント (別 id) は両方出す
    }.distinctBy { it.eventId to it.title }
}

@Composable
private fun EventCard(e: MockData.PaneEvent, onClick: () -> Unit, onMenu: (Offset) -> Unit) {
    var menuPos by remember { mutableStateOf(Offset.Zero) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .height(64.dp)
            .cardBg()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 時間列: 時刻/終日テキスト, 継続の縦線, 端の矢印を上から順に積む
        Column(
            Modifier.width(48.dp).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            e.parts.forEach { p ->
                when (p) {
                    is MockData.TimePart.Text ->
                        Text(p.value, fontSize = 12.sp, color = orb.text,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    MockData.TimePart.Bar ->
                        Box(Modifier.size(1.dp, 10.dp).background(orb.textLight))
                    MockData.TimePart.ArrowUp ->
                        Fa("arrow-up", size = 9.sp, color = orb.textLight,
                            modifier = Modifier.height(14.dp))
                    MockData.TimePart.ArrowDown ->
                        Fa("arrow-down", size = 9.sp, color = orb.textLight,
                            modifier = Modifier.height(14.dp))
                }
            }
        }
        Box(Modifier.colorDot(10.dp, Color(e.color)).padding(end = 0.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (e.icon.isEmpty()) e.title else "${e.icon} ${e.title}",
                fontSize = 14.sp, color = orb.text, maxLines = 1)
            if (e.sub.isNotEmpty()) {
                Text(e.sub, fontSize = 10.sp, color = orb.textLight, maxLines = 1)
            }
        }
        FaButton("ellipsis-vertical", onClick = { onMenu(menuPos) }, boxSize = 30.dp, size = 13.sp,
            modifier = Modifier.onGloballyPositioned { menuPos = it.boundsInRoot().bottomLeft })
    }
}

// ---------- ペインのドラッグ拡縮ジェスチャー ----------

/**
 * ドラッグ中のペイン高さは「下端(固定) - 指のy」を直接計算する.
 * 指に追従してヘッダー自体も上に動くため, ノードローカル座標の増分を積算すると
 * ノードの移動量分だけ相殺されて半速になる. 現在の高さとローカルyから逆算すれば
 * ノード移動の影響を受けない.
 */
private fun Modifier.paneGestures(
    currentH: () -> Int,
    onDrag: (targetH: Int) -> Unit,
    onDragEnd: () -> Unit,
    onTap: () -> Unit,
    onLongPress: (local: Offset) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val res = withTimeoutOrNull(550L) {
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull "up"
                if (ch.changedToUp()) return@withTimeoutOrNull "up"
                val dx = ch.position.x - down.position.x
                val dy = ch.position.y - down.position.y
                if (abs(dx) > 8 || abs(dy) > 8) return@withTimeoutOrNull "drag"
            }
            @Suppress("UNREACHABLE_CODE") ""
        }
        when (res) {
            "up" -> onTap()
            "drag" -> {
                // つかんだ位置 (ペイン上端からの距離). ドラッグ中このオフセットを保つ
                val grabDp = down.position.y.toDp().value
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    // ペイン下端から指までの高さ = 現在の高さ - 上端から指までの距離 + つかみ位置
                    val target = currentH() - ch.position.y.toDp().value + grabDp
                    onDrag(target.toInt())
                    if (ch.changedToUp()) break
                }
                onDragEnd()
            }
            null -> onLongPress(down.position)
        }
    }
}

// ---------- 自然言語登録ペイン ----------

@Composable
private fun QuickPane(vm: MainViewModel, ui: MainViewModel.UiState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxHdp = with(density) { constraints.maxHeight.toDp().value }.toInt()
        val clampH = (maxHdp * 0.85f).toInt()
        var input by remember { mutableStateOf("") }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(ui.quickH.dp.coerceAtMost(clampH.dp))
                .background(orb.bg)
                .padding(bottom = 8.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .paneGestures(
                        currentH = { vm.ui.value.quickH },
                        onDrag = { h -> vm.setQuickH(h, clampH) },
                        onDragEnd = {},
                        onTap = { vm.tapQuick(maxHdp) },
                        onLongPress = {},
                    ),
            ) {
                Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 4.dp).background(orb.panel, RoundedCornerShape(2.dp)))
                }
                Box(Modifier.fillMaxWidth().height(44.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("自然言語で登録", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = orb.text)
                    }
                    FaButton(
                        "xmark",
                        onClick = { vm.closeQuick() },
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                        boxSize = 36.dp,
                        size = 14.sp,
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(
                    "日時と予定を文章で入力することができます",
                    fontSize = 12.sp,
                    color = orb.textLight,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .background(orb.panel, RoundedCornerShape(8.dp)),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = orb.text),
                        singleLine = true,
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart) {
                                if (input.isEmpty()) Text("明日の15時に歯医者", fontSize = 15.sp, color = orb.textLight)
                                inner()
                            }
                        },
                    )
                    Row(
                        Modifier
                            .padding(start = 8.dp)
                            .height(44.dp)
                            .primaryBg()
                            .clickable { vm.quickAdd(input) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Fa("wand-magic-sparkles", size = 12.sp, color = orb.textOnPrimary)
                        Text("登録", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            color = orb.textOnPrimary, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

// ---------- ドロワー ----------

@Composable
private fun DrawerContent(
    ui: MainViewModel.UiState,
    vm: MainViewModel,
    onNav: (Route) -> Unit,
    showMenu: (List<MenuEntry>, Offset?) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text(
            "Orbing カレンダー",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = orb.text,
            modifier = Modifier.padding(top = 16.dp),
        )

        // アカウント: ネイティブ Google Sign-In で serverAuthCode を取得し,
        // BFF /login/android でセッションに交換する (ブラウザは開かない)
        val auth by vm.auth.collectAsStateWithLifecycle()
        val onGoogleLogin = rememberGoogleLogin(vm)
        val uriHandler = LocalUriHandler.current
        Column(Modifier.padding(top = 12.dp).cardBg().padding(12.dp)) {
            if (auth.loggedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Fa("circle-check", Modifier.size(22.dp), size = 16.sp, color = orb.primary)
                    Text("ログイン中", fontSize = 14.sp, color = orb.text,
                        modifier = Modifier.padding(start = 8.dp).weight(1f))
                    Text("ログアウト", fontSize = 12.sp, color = orb.primary,
                        modifier = Modifier.clickable { vm.logout() })
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(orb.panel, RoundedCornerShape(8.dp))
                        .clickable { onGoogleLogin() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("google", size = 15.sp, color = orb.text, style = FaIcons.Style.BRANDS)
                    Text("Googleでログイン", fontSize = 14.sp, color = orb.text,
                        modifier = Modifier.padding(start = 10.dp))
                }
                if (auth.loginFailed) {
                    Text(
                        "ログインに失敗しました. もう一度お試しください",
                        fontSize = 11.sp,
                        color = orb.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        // カレンダーリスト
        Column(Modifier.padding(top = 16.dp).cardBg().padding(12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.toggleCalList() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("カレンダーリスト", fontSize = 15.sp, color = orb.text, modifier = Modifier.weight(1f))
                Fa(if (ui.calListOpen) "chevron-up" else "chevron-right",
                    Modifier.size(28.dp), size = 12.sp, lineHeight = 28.sp)
                var calListMenuPos by remember { mutableStateOf(Offset.Zero) }
                FaButton("ellipsis-vertical",
                    onClick = {
                        showMenu(listOf(
                            MenuEntry("plus", "カレンダーを作成") { onNav(Route.CalendarCreator) },
                            MenuEntry("cloud-arrow-down", "他のカレンダーを追加") { onNav(Route.CalendarAdder) },
                            MenuEntry("eye", "全てを表示") { vm.setAllCalendars(true) },
                            MenuEntry("eye-slash", "全てを非表示") { vm.setAllCalendars(false) },
                        ), calListMenuPos)
                    },
                    boxSize = 28.dp, size = 14.sp,
                    modifier = Modifier.onGloballyPositioned { calListMenuPos = it.boundsInRoot().bottomLeft })
            }
            if (ui.calListOpen) {
                Column(Modifier.padding(top = 8.dp)) {
                    MockData.calendars.forEachIndexed { i, cal ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .height(44.dp)
                                .fieldBg(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Fa(
                                if (ui.calChecked[i]) "square-check" else "square",
                                Modifier
                                    .size(22.dp)
                                    .clickable { vm.setCalChecked(i, !ui.calChecked[i]) },
                                size = 20.sp,
                                color = orb.primary,
                            )
                            Box(Modifier.padding(horizontal = 10.dp).colorDot(10.dp, Color(cal.color)))
                            Text(cal.name, fontSize = 14.sp, color = orb.text,
                                maxLines = 1, modifier = Modifier.weight(1f))
                            if (cal.shared) {
                                Fa("users", Modifier.size(22.dp), size = 13.sp)
                            }
                            var calMenuPos by remember { mutableStateOf(Offset.Zero) }
                            FaButton("ellipsis-vertical",
                                onClick = {
                                    showMenu(listOf(
                                        MenuEntry("gear", "カレンダーの詳細") { onNav(Route.CalendarDetail) },
                                        MenuEntry("share-nodes", "共有設定") { onNav(Route.SharingConfig) },
                                        MenuEntry("user-plus", "期間指定の共有") { onNav(Route.ShareManage) },
                                        MenuEntry("trash", "カレンダーを削除") {},
                                    ), calMenuPos)
                                },
                                boxSize = 28.dp, size = 14.sp,
                                modifier = Modifier.onGloballyPositioned { calMenuPos = it.boundsInRoot().bottomLeft })
                        }
                    }
                }
            }
        }

        // セッションリスト
        Column(Modifier.padding(top = 16.dp).cardBg().padding(12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.toggleSession() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("セッションリスト", fontSize = 15.sp, color = orb.text, modifier = Modifier.weight(1f))
                Fa(if (ui.sessionOpen) "chevron-up" else "chevron-right",
                    Modifier.size(28.dp), size = 12.sp, lineHeight = 28.sp)
                var sessionMenuPos by remember { mutableStateOf(Offset.Zero) }
                FaButton("ellipsis-vertical",
                    onClick = {
                        showMenu(listOf(MenuEntry("trash", "全て削除") {}), sessionMenuPos)
                    },
                    boxSize = 28.dp, size = 14.sp,
                    modifier = Modifier.onGloballyPositioned { sessionMenuPos = it.boundsInRoot().bottomLeft })
            }
            if (ui.sessionOpen) {
                Column(Modifier.padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var q by remember { mutableStateOf("") }
                        androidx.compose.foundation.text.BasicTextField(
                            value = q,
                            onValueChange = { q = it },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .background(orb.panel, RoundedCornerShape(8.dp)),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = orb.text),
                            singleLine = true,
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.CenterStart) {
                                    if (q.isEmpty()) Text("カレンダーを検索...", fontSize = 13.sp, color = orb.textLight)
                                    inner()
                                }
                            },
                        )
                        Row(
                            Modifier
                                .padding(start = 8.dp)
                                .height(38.dp)
                                .background(orb.panel, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Fa("cloud-arrow-down", size = 11.sp)
                            Text("追加", fontSize = 12.sp, color = orb.text,
                                modifier = Modifier.padding(start = 5.dp))
                        }
                    }
                    Text(
                        "表示するカレンダーはありません",
                        fontSize = 12.sp,
                        color = orb.textLight,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
