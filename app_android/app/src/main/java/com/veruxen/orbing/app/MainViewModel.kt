package com.veruxen.orbing.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * メイン画面の UI 状態を保持する ViewModel.
 * 表示月・選択範囲・ペイン高さ・ドロワー内の開閉を管理する.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    data class UiState(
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
        /** セルに表示するイベントバーの最大数 (ちょうどこの本数でセルが満杯になる) */
        val maxBars: Int = 6,
    ) {
        /** ペインの予定一覧を出す高さか */
        val paneBodyVisible get() = paneH >= 160
    }

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    // ---------- 認証 (Google OAuth → BFF セッション) ----------

    /**
     * @param sessionId BFF が発行したセッション (DataStore に永続化)
     * @param grants /api/grants の認可状況 (type -> authorized)
     * @param loginFailed 直近の OAuth が unauthorized で戻った
     */
    data class AuthState(
        val sessionId: String? = null,
        val grants: Map<String, Boolean> = emptyMap(),
        val loginFailed: Boolean = false,
    ) {
        val loggedIn get() = !sessionId.isNullOrEmpty()
    }

    private val _auth = MutableStateFlow(AuthState())
    val auth: StateFlow<AuthState> = _auth

    // ---------- 個人設定 (DataStore 永続化) ----------

    private val _prefs = MutableStateFlow(UserPrefs())
    val prefs: StateFlow<UserPrefs> = _prefs

    /** 設定を更新して DataStore に永続化する */
    fun updatePrefs(transform: (UserPrefs) -> UserPrefs) {
        val next = transform(_prefs.value)
        _prefs.value = next
        if (next.maxBars != _ui.value.maxBars) {
            _ui.update { it.copy(maxBars = next.maxBars.coerceIn(2, 10)) }
        }
        viewModelScope.launch { PrefsStore.save(getApplication(), next) }
    }

    /** アイコンピッカーの選択履歴 (先頭が最新, 最大48件) */
    fun recordEmoji(char: String) = updatePrefs {
        it.copy(emojiHistory = (listOf(char) + it.emojiHistory.filter { c -> c != char }).take(48))
    }

    /** 設定を全て初期値に戻す */
    fun resetPrefs() {
        val d = UserPrefs()
        _prefs.value = d
        _ui.update { it.copy(maxBars = d.maxBars) }
        viewModelScope.launch { PrefsStore.reset(getApplication()) }
    }

    init {
        // 永続化されたセッションを復元し, BFF に認可状況を問い合わせる
        viewModelScope.launch {
            SessionStore.sessionId(getApplication()).collect { sid ->
                _auth.update { it.copy(sessionId = sid) }
                if (sid != null) refreshGrants()
            }
        }
        // 永続化された個人設定を復元する
        viewModelScope.launch {
            PrefsStore.prefs(getApplication()).collect { p ->
                _prefs.value = p
                if (p.maxBars != _ui.value.maxBars) _ui.update { it.copy(maxBars = p.maxBars) }
            }
        }
    }

    /** BFF /api/grants で認可状況を更新する. セッション切れなら未ログイン表示に戻す */
    fun refreshGrants() {
        val sid = _auth.value.sessionId ?: return
        viewModelScope.launch {
            val res = runCatching { BffClient.grants(sid) }.getOrNull()
            _auth.update {
                it.copy(grants = res?.grants?.mapValues { g -> g.value.authorized } ?: emptyMap())
            }
        }
    }

    /**
     * ネイティブ Google Sign-In を開始する.
     * 認可 UI が必要なら launchResolution で IntentSender を起動し,
     * 不要ならそのまま serverAuthCode を交換する
     */
    fun startGoogleAuth(context: Context, launchResolution: (IntentSender) -> Unit) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(BffClient.LOGIN_SCOPES.map(::Scope))
            .requestOfflineAccess(BffClient.WEB_CLIENT_ID, true)
            .build()
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                Log.d("OrbingAuth", "authorize hasResolution=${result.hasResolution()} code=${!result.serverAuthCode.isNullOrEmpty()} scopes=${result.grantedScopes}")
                if (result.hasResolution()) {
                    result.pendingIntent?.intentSender?.let(launchResolution)
                } else {
                    onServerAuthCode(result.serverAuthCode)
                }
            }
            .addOnFailureListener {
                Log.d("OrbingAuth", "authorize failed", it)
                _auth.update { it.copy(loginFailed = true) }
            }
    }

    /** 認可 UI から戻った Intent を処理する (キャンセル時は何もしない). 多段階 UI なので更に resolution があれば継続する */
    fun handleAuthIntent(data: Intent?, launchResolution: (IntentSender) -> Unit) {
        if (data == null) return
        val parsed = runCatching {
            Identity.getAuthorizationClient(getApplication()).getAuthorizationResultFromIntent(data)
        }
        parsed.exceptionOrNull()?.let { Log.d("OrbingAuth", "resultFromIntent failed", it) }
        val result = parsed.getOrNull() ?: run {
            _auth.update { it.copy(loginFailed = true) }
            return
        }
        Log.d("OrbingAuth", "authResult hasResolution=${result.hasResolution()} code=${!result.serverAuthCode.isNullOrEmpty()} scopes=${result.grantedScopes}")
        if (result.hasResolution()) {
            result.pendingIntent?.intentSender?.let(launchResolution)
        } else {
            onServerAuthCode(result.serverAuthCode)
        }
    }

    /** serverAuthCode を BFF /login/android でセッション ID に交換する */
    private fun onServerAuthCode(code: String?) {
        if (code.isNullOrEmpty()) {
            _auth.update { it.copy(loginFailed = true) }
            return
        }
        viewModelScope.launch {
            val sid = runCatching { BffClient.loginAndroid(code) }.getOrNull()
            if (sid != null) {
                SessionStore.save(getApplication(), sid)
                _auth.update { it.copy(loginFailed = false) }
                refreshGrants()
            } else {
                _auth.update { it.copy(loginFailed = true) }
            }
        }
    }

    /** Google OAuth のディープリンク (com.veruxen.orbing.app://authorized?sid=...) を処理する */
    fun handleDeepLink(url: String?) {
        val parsed = BffClient.parseDeepLink(url) ?: return
        val (authorized, sid) = parsed
        if (authorized && sid != null) {
            _auth.update { it.copy(loginFailed = false) }
            viewModelScope.launch { SessionStore.save(getApplication(), sid) }
        } else {
            _auth.update { it.copy(loginFailed = true) }
        }
    }

    /** BFF にログアウトを送ってからローカルのセッションを消す */
    fun logout() {
        val sid = _auth.value.sessionId ?: return
        viewModelScope.launch {
            runCatching { BffClient.logout(sid) }
            SessionStore.clear(getApplication())
            _auth.update { it.copy(grants = emptyMap()) }
        }
    }

    /** イベント一覧 (MockData のインメモリストア) */
    val events: StateFlow<List<MockData.MockEvent>> = MockData.eventFlow

    /** イベントの保存 (id <= 0 は新規) */
    fun saveEvent(e: MockData.MockEvent) = MockData.saveEvent(e)

    fun deleteEvent(id: Int) = MockData.deleteEvent(id)

    fun duplicateEvent(id: Int) = MockData.duplicateEvent(id)

    fun eventById(id: Int) = MockData.eventById(id)

    /** セルのイベントバー最大表示数 (個人設定) */
    fun setMaxBars(n: Int) = updatePrefs { it.copy(maxBars = n.coerceIn(2, 10)) }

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

    /** 今日のある月へ戻って今日セルを選択する (セルタップと同じ流れ) */
    fun goToday() {
        _ui.update { it.copy(year = MockData.MOCK_TODAY.first, month = MockData.MOCK_TODAY.second) }
        select(todayIdx())
        openPaneForSelection()
    }

    // ---------- 日付選択 ----------

    fun select(idx: Int) = _ui.update { it.copy(sel = idx..idx) }
    fun selectRange(lo: Int, hi: Int) = _ui.update { it.copy(sel = lo..hi) }

    /** 選択中セルをカスタム休日に登録/解除する (日付の右クリックメニュー) */
    fun toggleCustomHoliday() {
        val idx = _ui.value.sel?.first ?: return
        val (y, m, d) = dateOf(idx)
        val key = "%04d-%02d-%02d".format(y, m, d)
        updatePrefs { p ->
            p.copy(customHolidays = if (key in p.customHolidays) p.customHolidays - key else p.customHolidays + key)
        }
    }

    /** 選択中セルがカスタム休日か */
    fun selIsCustomHoliday(): Boolean {
        val idx = _ui.value.sel?.first ?: return false
        val (y, m, d) = dateOf(idx)
        return "%04d-%02d-%02d".format(y, m, d) in _prefs.value.customHolidays
    }

    /** 平坦化インデックス -> (日付, 年, 月). 月外セルは隣月を返す */
    fun dateOf(idx: Int): Triple<Int, Int, Int> {
        val st = _ui.value
        val weeks = MockData.weeksOf(st.year, st.month, _prefs.value.firstDayOfWeek)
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
        val weeks = MockData.weeksOf(st.year, st.month, _prefs.value.firstDayOfWeek)
        weeks.forEachIndexed { wi, week ->
            week.forEachIndexed { col, day -> if (day.today) return wi * 7 + col }
        }
        return 0
    }

    // ---------- 日付ペイン ----------

    /** 日付選択時はタイトルだけの最小化ペインを出す. 高さは自動では上げない */
    fun openPaneForSelection() {
        _ui.update { it.copy(paneOpen = true, quickOpen = false) }
    }

    fun setPaneH(h: Int, maxH: Int) {
        _ui.update { it.copy(paneH = h.coerceIn(84, maxH)) }
    }

    /** ドラッグ終了時: 十分開いていなければ最小化に戻す */
    fun settlePane() {
        if (_ui.value.paneH < 150) collapsePane()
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

    /** 自然言語ペインの登録: 入力テキストをタイトルに選択日 (なければ今日) の終日予定として追加 */
    fun quickAdd(title: String) {
        if (title.isNotBlank()) {
            val (y, m, d) = _ui.value.sel?.let { dateOf(it.first) } ?: MockData.MOCK_TODAY
            saveEvent(
                MockData.MockEvent(
                    title.trim(), "", MockData.calendars[0].color,
                    Triple(y, m, d), Triple(y, m, d), allDay = true, calIdx = 0,
                ),
            )
        }
        closeQuick()
    }

    /** 閉じたら予定一覧 (日付ペイン) に戻る — 選択日, なければ今日を表示 */
    fun closeQuick() {
        _ui.update { st ->
            val range = st.sel ?: todayIdx().let { it..it }
            st.copy(quickOpen = false, sel = range, paneOpen = true)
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
