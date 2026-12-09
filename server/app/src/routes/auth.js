/**
 * GET /auth/{photo-sharing,people,drive,microsoft} — 追加スコープ認可の開始。
 * 既存セッションに各権限を追加するため OAuth プロバイダの認証画面へ
 * リダイレクトする（コールバックは共通で /enable）
 */
import { AUTH_STATE_TTL_SECONDS, ADDITIONAL_AUTH, getAuthStateKey, redirectUriForHost } from '@/assets/constants.js';
import { redis } from '@/services/redis.js';
import { getOAuth2Client } from '@/services/google.js';
import { isMicrosoftConfigured, getMicrosoftAuthUrl } from '@/services/microsoft.js';
import { getSessionFromCookie } from '@/services/session.js';
import { getSession } from '@/services/realm.js';
import { parsePromptParam } from '@/services/utils.js';

/**
 * @param {AppHono} app
 */
export const registerAuthRoutes = (app) => {
  app.get('/auth/photo-sharing', startAdditionalAuth('photo-sharing'));
  app.get('/auth/people', startAdditionalAuth('people'));
  app.get('/auth/drive', startAdditionalAuth('drive'));
  app.get('/auth/microsoft', startAdditionalAuth('microsoft'));
};

// --- ヘルパー ---

/**
 * 認可タイプごとの開始ハンドラを生成する。
 * state を発行してセッションと認可タイプに紐づけ、コールバックでの CSRF を防ぐ
 * @param {AdditionalAuthType} type
 */
const startAdditionalAuth = (type) => async (/** @type {AppContext} */ c) => {
  // ネイティブクライアントは Cookie が無いため sid クエリでもセッションを解決する
  const session = (await getSessionFromCookie(c)) ?? getSession(c.req.query('sid') ?? '');

  // 未ログインの場合はメインのログインフローへリダイレクト
  if (!session) {
    return c.redirect('/login');
  }

  const { prompt, error } = parsePromptParam(c.req.query('prompt'));
  if (error) {
    return c.text(error, 400);
  }

  const isNative = c.req.query('client') === 'capacitor';
  const cfg = ADDITIONAL_AUTH[type];

  // Microsoft 連携はクライアント設定が無い環境では使えない
  if (cfg.provider === 'microsoft' && !isMicrosoftConfigured()) {
    return c.text('Microsoft integration is not configured', 501);
  }

  const state = crypto.randomUUID();
  await redis.set(
    getAuthStateKey(state),
    JSON.stringify({ s: session.id, t: type, ...(isNative ? { c: 'capacitor' } : {}) }),
    'EX',
    AUTH_STATE_TTL_SECONDS
  );

  const redirectUri = redirectUriForHost(c.req.header('host'), '/enable');

  if (cfg.provider === 'microsoft') {
    return c.redirect(getMicrosoftAuthUrl({ redirectUri, state, prompt }));
  }

  const client = getOAuth2Client(redirectUri);

  const authUrl = client.generateAuthUrl({
    access_type: 'offline',
    prompt: prompt ?? 'consent',
    include_granted_scopes: true,
    scope: cfg.scopes,
    state,
  });

  return c.redirect(authUrl);
};
