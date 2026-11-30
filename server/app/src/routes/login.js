/**
 * GET /login — Google の OAuth 認証画面へリダイレクトする。
 * ?prompt= を指定すると検証のうえ認可 URL へ転送する（アカウント切り替え用）
 * ?client=capacitor を指定すると state にクライアント種別を保持し、
 * コールバックでネイティブアプリへのディープリンクに振り分ける
 */
import { MAIN_SCOPES, AUTH_STATE_TTL_SECONDS, getAuthStateKey, redirectUriForHost } from '@/assets/constants.js';
import { redis } from '@/services/redis.js';
import { getOAuth2Client } from '@/services/google.js';
import { parsePromptParam } from '@/services/utils.js';

/**
 * @param {AppHono} app
 */
export const registerLoginRoutes = (app) => {
  app.get('/login', async (c) => {
    const { prompt, error } = parsePromptParam(c.req.query('prompt'));
    if (error) {
      return c.text(error, 400);
    }

    const oauthClient = getOAuth2Client(redirectUriForHost(c.req.header('host'), '/login-result'));

    // ネイティブクライアントはコールバック後にディープリンクでアプリへ戻すため、
    // state にクライアント種別を保持して /login-result で判別する
    let state;
    if (c.req.query('client') === 'capacitor') {
      state = crypto.randomUUID();
      await redis.set(getAuthStateKey(state), JSON.stringify({ c: 'capacitor' }), 'EX', AUTH_STATE_TTL_SECONDS);
    }

    const authUrl = oauthClient.generateAuthUrl({
      access_type: 'offline',
      prompt: prompt ?? 'consent',
      scope: MAIN_SCOPES,
      ...(state ? { state } : {}),
    });

    return c.redirect(authUrl);
  });
};
