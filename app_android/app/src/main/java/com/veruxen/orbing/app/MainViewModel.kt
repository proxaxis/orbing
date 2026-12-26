package com.veruxen.orbing.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore("orbing")

/**
 * メイン画面の UI 状態を保持する ViewModel.
 * 表示月・選択範囲・ペイン高さ・ビューモード・ドロワー内の開閉を管理する.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    enum class Mode { MONTH, VERTICAL, WEEK }

    data class UiState(
        val mode: Mode = Mode.MONTH,
        val year: Int = 2026,
        val month: Int = 12,
        /** 選択中の日付範囲 (グリッドの平坦化インデックス wi*7+col) */
        val sel: IntRange? = null,
        /** 日付ペイン (高さは dp) */
        val paneOpen: Boolean = false,
        val paneH: Int = 84,
        /** 自然言語登録ペイン */
        val quickOpen: Boolean = false,
        val quickH: Int = 200,
        /** ドロワー内の折りたたみ */
        val calListOpen: Boolean = true,
        val sessionOpen: Boolean = false,
        /** カレンダー行の表示チェック (MockData.calendars と同じ順序) */
        val calChecked: List<Boolean> = MockData.calendars.map { it.checked },
    ) {
        /** ペインの予定一覧を出す高さか */
        val paneBodyVisible get() = paneH >= 160
    }

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    private val modeKey = stringPreferencesKey("view_mode")

    init {
        // ビューモードだけ永続化する (実アプリの個人設定の最小限の移植)
        viewModelScope.launch {
            val saved = getApplication<Application>().settingsStore.data.first()[modeKey]
            saved?.let { s -> runCatching { Mode.valueOf(s) }.getOrNull() }
                ?.let { m -> _ui.update { it.copy(mode = m) } }
        }
    }

    fun setMode(mode: Mode) {
        _ui.update { it.copy(mode = mode) }
        viewModelScope.launch {
            getApplication<Application>().settingsStore.edit { it[modeKey] = mode.name }
        }
    }

    // ---------- 月移動 ----------

    private var lastShiftAt = 0L

    /** グリッドの左右スワイプで月を前後に移動する */
    fun shiftMonth(dir: Int) {
        // 同一ジェスチャーの二重発火対策
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastShiftAt < 300) return
        lastShiftAt = now
        _ui.update { st ->
            var y = st.year
            var m = st.month + dir
            if (m > 12) { y += (m - 1) / 12; m = (m - 1) % 12 + 1 }
            else if (m < 1) { y += (m - 12) / 12; m = 12 + (m - 1) % 12 }
            st.copy(year = y, month = m, sel = null)
        }
    }

    // ---------- 日付選択 ----------

    fun select(idx: Int) = _ui.update { it.copy(sel = idx..idx) }
    fun selectRange(lo: Int, hi: Int) = _ui.update { it.copy(sel = lo..hi) }

    /** 平坦化インデックス -> (日付, 年, 月). 月外セルは隣月を返す */
    fun dateOf(idx: Int): Triple<Int, Int, Int> {
        val st = _ui.value
        val weeks = MockData.weeksOf(st.year, st.month)
        val day = weeks[idx / 7][idx % 7]
        val (py, pm) = if (st.month == 1) st.year - 1 to 12 else st.year to st.month - 1
        val (ny, nm) = if (st.month == 12) st.year + 1 to 1 else st.year to st.month + 1
        return when {
            day.off && idx / 7 == 0 -> Triple(py, pm, day.num)
            day.off -> Triple(ny, nm, day.num)
            else -> Triple(st.year, st.month, day.num)
        }
    }

    fun todayIdx(): Int {
        val st = _ui.value
        val weeks = MockData.weeksOf(st.year, st.month)
        weeks.forEachIndexed { wi, week ->
            week.forEachIndexed { col, day -> if (day.today) return wi * 7 + col }
        }
        return 0
    }

    // ---------- 日付ペイン ----------

    fun openPaneForSelection() {
        _ui.update { it.copy(paneOpen = true, quickOpen = false, paneH = maxOf(it.paneH, 220)) }
    }

    fun setPaneH(h: Int, maxH: Int) {
        _ui.update { it.copy(paneH = h.coerceIn(84, maxH)) }
    }

    /** タップ: 半分未満なら画面の半分まで開く, 半分以上なら既定 (220dp) に戻す */
    fun tapPane(maxH: Int) {
        _ui.update {
            val half = maxH / 2
            it.copy(paneH = if (it.paneH < half) half else 220)
        }
    }

    /** ✕/縮めきった時: タイトルだけの最小化表示 (完全には閉じない) */
    fun collapsePane() = _ui.update { it.copy(paneH = 84) }

    // ---------- 自然言語登録ペイン ----------

    fun openQuick() {
        _ui.update { it.copy(quickOpen = true, paneOpen = false, quickH = maxOf(it.quickH, 200)) }
    }

    fun setQuickH(h: Int, maxH: Int) {
        _ui.update { it.copy(quickH = h.coerceIn(84, maxH)) }
    }

    fun tapQuick(maxH: Int) {
        _ui.update {
            val half = maxH / 2
            it.copy(quickH = if (it.quickH < half) half else 200)
        }
    }

    /** 閉じたら予定一覧 (日付ペイン) に戻る — 選択日, なければ今日を表示 */
    fun closeQuick() {
        _ui.update { st ->
            val range = st.sel ?: todayIdx().let { it..it }
            st.copy(quickOpen = false, sel = range, paneOpen = true, paneH = maxOf(st.paneH, 220))
        }
    }

    // ---------- ドロワー ----------

    fun toggleCalList() = _ui.update { it.copy(calListOpen = !it.calListOpen) }
    fun toggleSession() = _ui.update { it.copy(sessionOpen = !it.sessionOpen) }

    fun setCalChecked(i: Int, checked: Boolean) {
        MockData.calendars[i].checked = checked
        _ui.update { st -> st.copy(calChecked = st.calChecked.toMutableList().also { it[i] = checked }) }
    }

    fun setAllCalendars(visible: Boolean) {
        MockData.calendars.forEach { it.checked = visible }
        _ui.update { st -> st.copy(calChecked = st.calChecked.map { visible }) }
    }
}
