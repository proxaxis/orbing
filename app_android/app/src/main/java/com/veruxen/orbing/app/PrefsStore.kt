package com.veruxen.orbing.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 個人設定の永続化 (DataStore).
 * 実アプリは設定をサーバ/Drive 同期するが, ここではデバイスローカルに保存する.
 */
private val Context.prefsStore by preferencesDataStore("orbit_prefs")

/** 個人設定一式 */
data class UserPrefs(
    val theme: String = "SYSTEM",            // SYSTEM | LIGHT | DARK
    val firstDayOfWeek: Int = 0,             // 0=日曜 .. 6=土曜
    val cellHeightMode: String = "VARIABLE", // FIXED=常に最小セル高 | VARIABLE=画面に合わせて引き延ばし
    val allDayBarStyle: String = "FILL",     // FILL=塗りつぶし | DOT=ドット
    val timedBarStyle: String = "FILL",
    val fabLeft: Boolean = false,            // クイック登録ボタンを左下に
    val maxBars: Int = 6,                    // セルのイベント最大表示数
    val weekendDays: Set<Int> = setOf(0, 6), // 休日扱いの曜日 (dow)
    val weekendColor: Long = 0xFFD64541,     // 休日曜日の数字色
    val holidayColor: Long = 0xFFD64541,     // 日本の祝日の数字色
    val customHolidayColor: Long = 0xFF9C6B57, // カスタム休日の数字色
    val weekdayLabels: List<String> = listOf("日", "月", "火", "水", "木", "金", "土"),
    val customHolidays: Set<String> = emptySet(), // "yyyy-MM-dd"
    val weatherLocation: String = "",
    val alarmDefault: String = "10分前",
    val notifyTime: String = "09:00",
    val syncInterval: String = "15分",
    val llmModel: String = "標準モデル",
    val emojiHistory: List<String> = emptyList(),
    val emojiOverrides: Map<String, String> = emptyMap(), // 絵文字 -> カテゴリ上書き
)

object PrefsStore {
    private val K_THEME = stringPreferencesKey("theme")
    private val K_FIRST_DOW = intPreferencesKey("first_dow")
    private val K_CELL_HEIGHT = stringPreferencesKey("cell_height_mode")
    private val K_ALLDAY_STYLE = stringPreferencesKey("allday_bar_style")
    private val K_TIMED_STYLE = stringPreferencesKey("timed_bar_style")
    private val K_FAB_LEFT = booleanPreferencesKey("fab_left")
    private val K_MAX_BARS = intPreferencesKey("max_bars")
    private val K_WEEKEND_DAYS = stringPreferencesKey("weekend_days")
    private val K_WEEKEND_COLOR = longPreferencesKey("weekend_color")
    private val K_HOLIDAY_COLOR = longPreferencesKey("holiday_color")
    private val K_CUSTOM_HOLIDAY_COLOR = longPreferencesKey("custom_holiday_color")
    private val K_WEEKDAY_LABELS = stringPreferencesKey("weekday_labels")
    private val K_CUSTOM_HOLIDAYS = stringPreferencesKey("custom_holidays")
    private val K_WEATHER_LOC = stringPreferencesKey("weather_location")
    private val K_ALARM_DEFAULT = stringPreferencesKey("alarm_default")
    private val K_NOTIFY_TIME = stringPreferencesKey("notify_time")
    private val K_SYNC_INTERVAL = stringPreferencesKey("sync_interval")
    private val K_LLM_MODEL = stringPreferencesKey("llm_model")
    private val K_EMOJI_HISTORY = stringPreferencesKey("emoji_history")
    private val K_EMOJI_OVERRIDES = stringPreferencesKey("emoji_overrides")

    private val D = UserPrefs()

    private fun parseInts(csv: String?): Set<Int> =
        csv?.split(',')?.mapNotNull { it.toIntOrNull() }?.toSet() ?: D.weekendDays

    fun prefs(context: Context): Flow<UserPrefs> =
        context.prefsStore.data.map { p ->
            UserPrefs(
                theme = p[K_THEME] ?: D.theme,
                firstDayOfWeek = p[K_FIRST_DOW] ?: D.firstDayOfWeek,
                cellHeightMode = p[K_CELL_HEIGHT] ?: D.cellHeightMode,
                allDayBarStyle = p[K_ALLDAY_STYLE] ?: D.allDayBarStyle,
                timedBarStyle = p[K_TIMED_STYLE] ?: D.timedBarStyle,
                fabLeft = p[K_FAB_LEFT] ?: D.fabLeft,
                maxBars = p[K_MAX_BARS] ?: D.maxBars,
                weekendDays = if (p.contains(K_WEEKEND_DAYS)) parseInts(p[K_WEEKEND_DAYS]) else D.weekendDays,
                weekendColor = p[K_WEEKEND_COLOR] ?: D.weekendColor,
                holidayColor = p[K_HOLIDAY_COLOR] ?: D.holidayColor,
                customHolidayColor = p[K_CUSTOM_HOLIDAY_COLOR] ?: D.customHolidayColor,
                weekdayLabels = p[K_WEEKDAY_LABELS]?.split('\u001F')?.takeIf { it.size == 7 } ?: D.weekdayLabels,
                customHolidays = p[K_CUSTOM_HOLIDAYS]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: D.customHolidays,
                weatherLocation = p[K_WEATHER_LOC] ?: D.weatherLocation,
                alarmDefault = p[K_ALARM_DEFAULT] ?: D.alarmDefault,
                notifyTime = p[K_NOTIFY_TIME] ?: D.notifyTime,
                syncInterval = p[K_SYNC_INTERVAL] ?: D.syncInterval,
                llmModel = p[K_LLM_MODEL] ?: D.llmModel,
                emojiHistory = p[K_EMOJI_HISTORY]?.split('\u001F')?.filter { it.isNotBlank() } ?: D.emojiHistory,
                emojiOverrides = p[K_EMOJI_OVERRIDES]
                    ?.split('\u001F')
                    ?.mapNotNull { e -> e.split('\u001E', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
                    ?.toMap() ?: D.emojiOverrides,
            )
        }

    suspend fun save(context: Context, u: UserPrefs) {
        context.prefsStore.edit { p ->
            p[K_THEME] = u.theme
            p[K_FIRST_DOW] = u.firstDayOfWeek
            p[K_CELL_HEIGHT] = u.cellHeightMode
            p[K_ALLDAY_STYLE] = u.allDayBarStyle
            p[K_TIMED_STYLE] = u.timedBarStyle
            p[K_FAB_LEFT] = u.fabLeft
            p[K_MAX_BARS] = u.maxBars
            p[K_WEEKEND_DAYS] = u.weekendDays.sorted().joinToString(",")
            p[K_WEEKEND_COLOR] = u.weekendColor
            p[K_HOLIDAY_COLOR] = u.holidayColor
            p[K_CUSTOM_HOLIDAY_COLOR] = u.customHolidayColor
            p[K_WEEKDAY_LABELS] = u.weekdayLabels.joinToString("\u001F")
            p[K_CUSTOM_HOLIDAYS] = u.customHolidays.sorted().joinToString(",")
            p[K_WEATHER_LOC] = u.weatherLocation
            p[K_ALARM_DEFAULT] = u.alarmDefault
            p[K_NOTIFY_TIME] = u.notifyTime
            p[K_SYNC_INTERVAL] = u.syncInterval
            p[K_LLM_MODEL] = u.llmModel
            p[K_EMOJI_HISTORY] = u.emojiHistory.joinToString("\u001F")
            p[K_EMOJI_OVERRIDES] = u.emojiOverrides.entries.joinToString("\u001F") { "${it.key}\u001E${it.value}" }
        }
    }

    /** 設定を初期値へ戻す */
    suspend fun reset(context: Context) {
        context.prefsStore.edit { it.clear() }
    }
}
