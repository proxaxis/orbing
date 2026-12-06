/**
 * GET /api/grants — 現在の Google API 認可状況を返す。
 * セッションのユーザが持つ OAuthGrant を認可タイプごとに返し、
 * クライアントが設定画面の連携状態表示に利用する。
 * グラントの存在を返すだけで、Google 側での revoke は
 * トークン利用時 (GET /api/token 等) に検知・削除される点に注意。
 */
import { ADDITIONAL_AUTH_TYPES } from '@/assets/constants.js';
import { getGrant } from '@/services/realm.js';
import { getSessionFromCookie } from '@/services/session.js';

/**
 * @param {AppHono} app
 */
export const registerGrantsRoutes = (app) => {
  app.get('/api/grants', async (c) => {
    const session = await getSessionFromCookie(c);
    if (!session) {
      return c.json({ error: 'UNAUTHORIZED' }, 401);
    }

    /** @type {Record<string, { authorized: boolean, scopes: string[] }>} */
    const grants = {};
    for (const type of ['main', ...ADDITIONAL_AUTH_TYPES]) {
      const grant = getGrant(session.userId, type);
      grants[type] = { authorized: !!grant, scopes: grant ? [...grant.scopes] : [] };
    }
    return c.json({ grants });
  });
};
