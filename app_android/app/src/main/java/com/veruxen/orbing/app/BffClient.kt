package com.veruxen.orbing.app

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * BFF (Backend-For-Frontend) との通信クライアント.
 * Google API は直接呼ばず `POST {BFF}/request` で転送依頼し, 結果を
 * `GET /request/{id}` でポーリングする. 認証は X-Orbit-Session ヘッダー.
 * (client/app/src/services/bff-request.js, native-session.js と同じ仕様)
 */
object BffClient {

    /** BFF サーバのベース URL (client/app/.env の VITE_BFF_APP_BASE_URL と同じ) */
    const val BASE_URL = "https://sv.orbing.veruxen.com"

    /** ネイティブセッションヘッダ名 (server NATIVE_SESSION_HEADER) */
    const val SESSION_HEADER = "X-Orbit-Session"

    private const val POLL_INTERVAL_MS = 250L
    private const val POLL_TIMEOUT_MS = 60_000L

    private val json = Json { ignoreUnknownKeys = true }

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(json) }
    }

    /**
     * Google OAuth 開始用の BFF 認証 URL を構築する.
     * client=capacitor でコールバックをディープリンクに振り分けさせる
     * (sid を既に持っていれば引き継ぐ. Capacitor 版と同じ規約)
     */
    fun loginUrl(sessionId: String? = null): String {
        val url = StringBuilder("$BASE_URL/login?client=capacitor")
        if (!sessionId.isNullOrEmpty()) url.append("&sid=").append(sessionId)
        return url.toString()
    }

    /** 追加スコープ認可 URL (photo-sharing / people / drive / microsoft) */
    fun additionalAuthUrl(type: String, sessionId: String? = null): String {
        val url = StringBuilder("$BASE_URL/auth/$type?client=capacitor")
        if (!sessionId.isNullOrEmpty()) url.append("&sid=").append(sessionId)
        return url.toString()
    }

    /** ディープリンク URL を解釈して (authorized: Boolean, sessionId) を返す */
    fun parseDeepLink(url: String?): Pair<Boolean, String?>? {
        if (url == null) return null
        val uri = android.net.Uri.parse(url)
        if (uri.scheme != "com.veruxen.orbing.app") return null
        return when (uri.host) {
            "authorized" -> true to uri.getQueryParameter("sid")
            "unauthorized" -> false to null
            else -> null
        }
    }

    // ---------- レスポンス型 ----------

    @Serializable
    data class Grant(val authorized: Boolean = false, val scopes: List<String> = emptyList())

    @Serializable
    data class GrantsResponse(val grants: Map<String, Grant> = emptyMap())

    @Serializable
    data class TokenResponse(val gAccessToken: String? = null, val error: String? = null)

    @Serializable
    data class RequestEnqueue(val requestId: String)

    /** 上流レスポンス (BFF が Google API 呼び出し結果を詰め替えたもの) */
    @Serializable
    data class UpstreamResponse(
        val status: Int = 0,
        val headers: Map<String, String> = emptyMap(),
        val bodyBase64: String = "",
    ) {
        fun bodyText(): String = String(android.util.Base64.decode(bodyBase64, android.util.Base64.DEFAULT))
    }

    @Serializable
    data class RequestResult(
        val state: String = "pending",
        val response: UpstreamResponse? = null,
        val responses: List<UpstreamResponse>? = null,
        val error: JsonObject? = null,
    )

    /** BFF へ転送するリクエスト 1 件 */
    @Serializable
    data class ApiRequest(
        val service: String,
        val method: String,
        val url: String,
        val headers: Map<String, String>? = null,
        val body: JsonObject? = null,
        val bodyBase64: String? = null,
        val accessToken: String? = null,
    )

    // ---------- 認証系 ----------

    /** GET /api/grants — 認可状況. セッション無効なら null */
    suspend fun grants(sessionId: String): GrantsResponse? {
        val res = client.get("$BASE_URL/api/grants") { header(SESSION_HEADER, sessionId) }
        return if (res.status.isSuccess()) res.body() else null
    }

    /** GET /api/token?t=... — 有効な Google アクセストークンを取得 */
    suspend fun apiToken(sessionId: String, type: String? = null): TokenResponse {
        val res = client.get("$BASE_URL/api/token") {
            header(SESSION_HEADER, sessionId)
            if (type != null) parameter("t", type)
        }
        return if (res.status.isSuccess()) res.body() else TokenResponse(error = res.status.toString())
    }

    /** POST /logout — BFF 側のセッションを破棄 */
    suspend fun logout(sessionId: String) {
        runCatching {
            client.post("$BASE_URL/logout") { header(SESSION_HEADER, sessionId) }
        }
    }

    // ---------- /request 転送 ----------

    /**
     * BFF の /request に API リクエストをキュー投入し, 結果をポーリングする.
     * @return 上流レスポンスの再構築. キュー失敗・タイムアウト時は null
     */
    suspend fun postBffRequest(sessionId: String, request: ApiRequest): UpstreamResponse? {
        val res = client.post("$BASE_URL/request") {
            header(SESSION_HEADER, sessionId)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (res.status != HttpStatusCode.Accepted && !res.status.isSuccess()) return null
        val requestId = res.body<RequestEnqueue>().requestId

        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val poll = client.get("$BASE_URL/request/$requestId") { header(SESSION_HEADER, sessionId) }
            if (!poll.status.isSuccess()) return null
            val result = poll.body<RequestResult>()
            if (result.state == "done") return result.response ?: result.responses?.firstOrNull()
            if (result.state != "pending") return null
            delay(POLL_INTERVAL_MS)
        }
        return null
    }
}
