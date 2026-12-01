/**
 * Capacitor ネイティブアプリ向けのセッション管理。
 * Google OAuth は外部ブラウザで行われるためセッション Cookie が WebView に渡らない。
 * BFF はコールバックで com.veruxen.orbing.app:// ディープリンク経由のセッション ID を返し、
 * 以降の API 呼び出しは X-Orbit-Session ヘッダーで認証する
 */

const STORAGE_KEY = 'orbit-native-session';
export const NATIVE_SESSION_HEADER = 'X-Orbit-Session';
const BFF_BASE_URL = (import.meta.env.VITE_BFF_APP_BASE_URL ?? '').replace(/\/$/, '');

/** @type {string | null} Worker コンテキストで postMessage 経由で注入されたセッション ID */
let workerSessionId = null;

/**
 * Worker 内で使用するセッション ID を注入する（Worker には localStorage が無いため）
 * @param {string | null | undefined} sessionId
 */
export const setWorkerSessionId = (sessionId) => {
  workerSessionId = sessionId ?? null;
};

/**
 * Capacitor ネイティブ上で動作しているか
 * @returns {boolean}
 */
export const isNativeApp = () => Boolean(globalThis.Capacitor?.isNativePlatform?.());

/**
 * ネイティブアプリに保存されたセッション ID を返す（Web/未保存なら null）。
 * Worker コンテキストでは localStorage が無いため setWorkerSessionId の値を使う
 * @returns {string | null}
 */
export const getNativeSessionId = () => {
  if (typeof localStorage === 'undefined') return workerSessionId;
  return isNativeApp() ? localStorage.getItem(STORAGE_KEY) : null;
};

/**
 * セッション ID を保存・削除する（ネイティブ以外では何もしない）
 * @param {string | null} sessionId
 */
export const setNativeSessionId = (sessionId) => {
  if (!isNativeApp()) return;
  if (sessionId) localStorage.setItem(STORAGE_KEY, sessionId);
  else localStorage.removeItem(STORAGE_KEY);
};

/**
 * BFF への fetch に付与するセッションヘッダー（Web・未ログインでは空オブジェクト）
 * @returns {Record<string, string>}
 */
export const nativeSessionHeaders = () => {
  const sessionId = getNativeSessionId();
  return sessionId ? { [NATIVE_SESSION_HEADER]: sessionId } : {};
};

/**
 * BFF の認証系 URL (/login, /auth/*) を構築する。
 * ネイティブではコールバックをアプリへ戻すため client=capacitor と
 * セッション ID (sid) をクエリに付与する
 * @param {string} path '/login?prompt=select_account' などパス+クエリ
 * @returns {string}
 */
export const buildBffAuthUrl = (path) => {
  const url = new URL(`${BFF_BASE_URL}${path}`);
  if (isNativeApp()) {
    url.searchParams.set('client', 'capacitor');
    const sessionId = getNativeSessionId();
    if (sessionId) url.searchParams.set('sid', sessionId);
  }
  return url.toString();
};

/**
 * com.veruxen.orbing.app:// ディープリンクを解釈して画面遷移とセッション保存を行う。
 * appUrlOpen イベントやコールドスタートの launch URL から呼ぶ
 * @param {string} url
 */
export const handleNativeDeepLink = (url) => {
  try {
    const parsed = new URL(url);
    if (parsed.protocol !== 'com.veruxen.orbing.app:') return;
    const sessionId = parsed.searchParams.get('sid');
    if (sessionId) setNativeSessionId(sessionId);
    const path = parsed.hostname === 'unauthorized' ? '/unauthorized' : '/authorized';
    const t = parsed.searchParams.get('t');
    return { path, query: t ? { t } : {} };
  } catch {
    return null;
  }
};
