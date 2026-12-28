package com.veruxen.orbing.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * ネイティブ用セッション ID の永続化.
 * Google OAuth は外部ブラウザで行うためセッション Cookie がアプリに渡らない.
 * BFF はコールバックでディープリンク経由のセッション ID を返し,
 * 以降の API 呼び出しは X-Orbit-Session ヘッダーで認証する.
 * (client/app/src/services/native-session.js と同じ仕組み)
 */
private val Context.sessionStore by preferencesDataStore("orbit_session")

object SessionStore {
    private val KEY_SESSION_ID = stringPreferencesKey("session_id")

    /** 保存済みセッション ID (未ログインなら null) */
    fun sessionId(context: Context): Flow<String?> =
        context.sessionStore.data.map { it[KEY_SESSION_ID] }

    suspend fun save(context: Context, sessionId: String) {
        context.sessionStore.edit { it[KEY_SESSION_ID] = sessionId }
    }

    suspend fun clear(context: Context) {
        context.sessionStore.edit { it.remove(KEY_SESSION_ID) }
    }
}
