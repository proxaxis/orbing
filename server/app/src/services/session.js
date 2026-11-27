/**
 * 署名付きセッション Cookie と Realm セッションの橋渡し
 */
import { getSignedCookie, setSignedCookie } from 'hono/cookie';
import { SESSION_SECRET, SESSION_COOKIE_OPTIONS, NATIVE_SESSION_HEADER } from '@/assets/constants.js';
import { getSession } from '@/services/realm.js';

/**
 * Cookie 内の署名付きセッション ID を検証して返す（署名不正・未設定なら false）
 * @param {AppContext} c
 * @returns {Promise<string | false>}
 */
export const getSessionIdFromCookie = async (c) =>
  (await getSignedCookie(c, SESSION_SECRET, 'session_id')) ?? false;

/**
 * リクエストからセッション ID を解決する。
 * Cookie を優先し、無ければネイティブクライアント用のセッションヘッダーを使う。
 * ヘッダー値は Realm のセッション ID そのもの（存在確認が実質的な検証）
 * @param {AppContext} c
 * @returns {Promise<string | false>}
 */
export const getSessionIdFromRequest = async (c) =>
  (await getSessionIdFromCookie(c)) || (c.req.header(NATIVE_SESSION_HEADER) ?? false);

/**
 * Cookie またはセッションヘッダーから有効な Realm セッションを解決する
 * @param {AppContext} c
 * @returns {Promise<RealmSession | null>}
 */
export const getSessionFromCookie = async (c) => {
  const sessionId = await getSessionIdFromRequest(c);
  return sessionId ? getSession(sessionId) : null;
};

/**
 * 署名付き HttpOnly Cookie をブラウザに付与する
 * @param {AppContext} c
 * @param {string} sessionId
 * @returns {Promise<void>}
 */
export const setSessionCookie = async (c, sessionId) => {
  await setSignedCookie(c, 'session_id', sessionId, SESSION_SECRET, SESSION_COOKIE_OPTIONS);
};
