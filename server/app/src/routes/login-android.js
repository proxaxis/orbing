/**
 * POST /login/android — ネイティブアプリの Google Sign-In ログイン。
 * アプリが AuthorizationClient で取得した serverAuthCode (Web クライアント宛) を
 * 交換し、User/OAuthGrant を保存してセッション ID を JSON で返す (Cookie 不使用)
 */
import { google } from 'googleapis';
import { env, MAIN_SCOPES } from '@/assets/constants.js';
import { createSession, upsertUser, upsertGrant } from '@/services/realm.js';
import { getGoogleUserId } from '@/services/google.js';
import { errMessage } from '@/services/utils.js';

/**
 * @param {AppHono} app
 */
export const registerLoginAndroidRoutes = (app) => {
  app.post('/login/android', async (c) => {
    const body = await c.req.json().catch(() => null);
    const code = body?.code;
    if (typeof code !== 'string' || !code) {
      return c.json({ error: 'code required' }, 400);
    }

    // serverAuthCode の交換は redirect_uri="" が必須。コンストラクタ経由では空文字が
    // undefined に潰される (redirectUri || redirect_uris[0]) のでプロパティに直接代入する
    const client = new google.auth.OAuth2(env.GOOGLE_CLIENT_ID, env.GOOGLE_CLIENT_SECRET);
    /** @type {any} */ (client).redirectUri = '';
    let tokens;
    try {
      ({ tokens } = await client.getToken(code));
    } catch (err) {
      console.error('Failed to exchange android auth code:', errMessage(err), JSON.stringify(/** @type {any} */ (err)?.response?.data ?? null));
      return c.json({ error: 'unauthorized' }, 401);
    }

    /** @type {string | null | undefined} */
    let userId;
    try {
      client.setCredentials(tokens);
      userId = await getGoogleUserId(client, tokens);
    } catch (err) {
      console.error('Failed to fetch Google user info:', errMessage(err));
    }
    if (!userId) {
      return c.json({ error: 'unauthorized' }, 401);
    }

    upsertUser(userId);
    upsertGrant(userId, 'main', {
      scopes: tokens.scope ? tokens.scope.split(' ') : MAIN_SCOPES,
      accessToken: tokens.access_token ?? null,
      refreshToken: tokens.refresh_token ?? null,
      expiresAt: tokens.expiry_date ? new Date(tokens.expiry_date) : null,
    });

    return c.json({ sessionId: createSession(userId) });
  });
};
