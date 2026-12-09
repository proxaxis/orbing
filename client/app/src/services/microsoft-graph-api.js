/**
 * Microsoft Graph API の呼び出しを担うサービス。
 * Google API 系サービスと同じく直接 API は呼ばず、BFF の /request 経由で
 * service='graph' として転送する（BFF が microsoft グラントのトークンを付与する）。
 * Vue/Pinia には依存しない。
 */
import { postBffRequest } from '@/services/bff-request.js';

/** @type {string} Graph API のベース URL（BFF の許可リストではこのホストのみ通る） */
export const GRAPH_API_BASE_URL = 'https://graph.microsoft.com/v1.0';

/** @type {(() => Promise<string|null>)|null} 401 時のトークン再取得コールバック（外部から注入） */
let tokenRefresher = null;

/**
 * 401 時のトークン再取得コールバックを注入する
 * @param {() => Promise<string|null>} refresher
 * @returns {void}
 */
export function setTokenRefresher(refresher) {
  tokenRefresher = refresher;
}

/**
 * Graph API へのリクエストを BFF 経由で送信する。上流 401 時は注入された
 * リフレッシャでトークンを取り直して 1 回だけ再試行する
 * @param {string} token Microsoft アクセストークン（BFF 側グラントの予備として渡す）
 * @param {'GET'|'POST'|'PUT'|'PATCH'|'DELETE'} method HTTP メソッド
 * @param {string} path /me/... 形式のパスまたは @odata.nextLink の完全 URL
 * @param {{ query?: Record<string, any>, body?: any, headers?: Record<string, string> }} [options]
 * @returns {Promise<any>} レスポンスボディ
 */
async function fetchGraphAPI(token, method, path, { query = {}, body = null, headers = {} } = {}) {
  const url = new URL(path.startsWith('http') ? path : `${GRAPH_API_BASE_URL}${path}`);
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, String(value));
  }
  /** @type {BffApiRequest} */
  const request = {
    service: 'graph',
    method,
    url: url.toString(),
    headers: { Prefer: 'outlook.timezone="UTC"', ...headers },
    accessToken: token,
    ...(body != null ? { body } : {}),
  };

  let res = await postBffRequest(request);
  if (res.status === 401) {
    const refreshed = (await tokenRefresher?.()) ?? null;
    if (refreshed) {
      request.accessToken = refreshed;
      res = await postBffRequest(request);
    }
  }

  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const error = new Error(data?.error?.message ?? `Graph API: ${method} ${res.status}`);
    Object.assign(error, { status: res.status, details: data });
    throw error;
  }
  return data;
}

/** @type {number} ページネーションの安全上限（@odata.nextLink の打ち切り回数） */
const MAX_PAGES = 10;

/**
 * 既定カレンダーの指定期間の予定を取得する。
 * calendarView は繰り返しイベントを発生回ごとのインスタンスに展開して返す
 * @param {string} token アクセストークン
 * @param {{ startDateTime: string, endDateTime: string, top?: number }} params 期間（ISO 8601）
 * @returns {Promise<any[]>} Graph event の配列
 */
export async function listCalendarView(token, { startDateTime, endDateTime, top = 50 }) {
  /** @type {any[]} */
  const items = [];
  /** @type {string} */
  let next = '/me/calendarView';
  /** @type {Record<string, any>|null} */
  let query = { startDateTime, endDateTime, $top: top };
  for (let page = 0; next && page < MAX_PAGES; page++) {
    const data = await fetchGraphAPI(token, 'GET', next, { query });
    if (Array.isArray(data?.value)) items.push(...data.value);
    next = data?.['@odata.nextLink'] ?? '';
    // nextLink はパラメータ込みの完全 URL なので以降のページはそのまま使う
    query = null;
  }
  return items;
}

/**
 * 既定カレンダーのイベントを ID で取得する
 * @param {string} token アクセストークン
 * @param {string} eventId Graph のイベント ID
 * @returns {Promise<any|null>} Graph event（見つからなければ null）
 */
export async function getEvent(token, eventId) {
  try {
    return await fetchGraphAPI(token, 'GET', `/me/events/${encodeURIComponent(eventId)}`);
  } catch (error) {
    if (/** @type {any} */ (error)?.status === 404) return null;
    throw error;
  }
}

/**
 * 既定カレンダーの予定をキーワード検索する。
 * Graph の $search は件名・本文・出席者を対象にする。ConsistencyLevel: eventual が必須。
 * 繰り返しイベントはマスターとして返る（発生回展開はしない）
 * @param {string} token アクセストークン
 * @param {string} text 検索キーワード
 * @returns {Promise<any[]>} Graph event の配列
 */
export async function searchEvents(token, text) {
  const data = await fetchGraphAPI(token, 'GET', '/me/events', {
    query: { $search: `"${text}"`, $top: 50 },
    headers: { ConsistencyLevel: 'eventual' },
  });
  return Array.isArray(data?.value) ? data.value : [];
}
