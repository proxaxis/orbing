/**
 * Microsoft Graph (Teams/Outlook カレンダー連携) の OAuth・トークン管理。
 * google.js と同じく OAuthGrant にトークンを保持し、type === 'microsoft' の
 * グラントを対象とする。ライブラリは使わず v2 エンドポイントへ直接 POST する
 */
import { env, MICROSOFT_SCOPES, ACCESS_TOKEN_REFRESH_MARGIN_MS } from '@/assets/constants.js';
import { realm } from '@/services/realm.js';

/** Microsoft ID プラットフォームの v2 エンドポイント基底。テナント未指定なら共通 (common) */
const authority = () => `https://login.microsoftonline.com/${env.MICROSOFT_TENANT_ID || 'common'}/oauth2/v2.0`;

/**
 * Microsoft 連携のクライアント設定が揃っているか。
 * 未設定の環境では /auth/microsoft が 501 を返し、関連機能は使えない
 * @returns {boolean}
 */
export const isMicrosoftConfigured = () => !!(env.MICROSOFT_CLIENT_ID && env.MICROSOFT_CLIENT_SECRET);

/**
 * Microsoft の認可 URL を生成する
 * @param {{ redirectUri: string, state: string, prompt?: string|null }} params
 * @returns {string}
 */
export const getMicrosoftAuthUrl = ({ redirectUri, state, prompt }) => {
  const url = new URL(`${authority()}/authorize`);
  url.searchParams.set('client_id', env.MICROSOFT_CLIENT_ID);
  url.searchParams.set('response_type', 'code');
  url.searchParams.set('redirect_uri', redirectUri);
  url.searchParams.set('response_mode', 'query');
  url.searchParams.set('scope', MICROSOFT_SCOPES.join(' '));
  url.searchParams.set('state', state);
  if (prompt) url.searchParams.set('prompt', prompt);
  return url.toString();
};

/**
 * token エンドポイントへ POST する。失敗時は GaxiosError と同形状の
 * { response: { status, data } } を持つエラーを投げる（isInvalidGrantError の共通判定用）
 * @param {Record<string, string>} params
 * @returns {Promise<any>} トークンレスポンス
 */
const postTokenRequest = async (params) => {
  const res = await fetch(`${authority()}/token`, {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      client_id: env.MICROSOFT_CLIENT_ID ?? '',
      client_secret: env.MICROSOFT_CLIENT_SECRET ?? '',
      ...params,
    }),
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const error = /** @type {any} */ (new Error(data?.error_description ?? data?.error ?? `Microsoft token request failed (${res.status})`));
    error.response = { status: res.status, data };
    throw error;
  }
  return data;
};

/**
 * 認可コードをトークンに交換する
 * @param {string} code
 * @param {string} redirectUri
 * @returns {Promise<any>} { access_token, refresh_token, expires_in, scope, ... }
 */
export const exchangeMicrosoftCode = (code, redirectUri) =>
  postTokenRequest({
    grant_type: 'authorization_code',
    code,
    redirect_uri: redirectUri,
    scope: MICROSOFT_SCOPES.join(' '),
  });

/**
 * @param {RealmOAuthGrant | null | undefined} grant
 */
export const isAccessTokenValid = (grant) =>
  !!grant?.accessToken && !!grant?.expiresAt && grant.expiresAt.getTime() > Date.now() + ACCESS_TOKEN_REFRESH_MARGIN_MS;

/**
 * refresh_token で更新して REALM を書き戻す。invalid_grant は呼び出し側で処理する
 * @param {RealmOAuthGrant} grant
 * @returns {Promise<string | null>}
 */
export const refreshGrantToken = async (grant) => {
  const data = await postTokenRequest({
    grant_type: 'refresh_token',
    refresh_token: grant.refreshToken ?? '',
    scope: MICROSOFT_SCOPES.join(' '),
  });
  realm.write(() => {
    grant.accessToken = data.access_token ?? grant.accessToken;
    if (data.refresh_token) {
      grant.refreshToken = data.refresh_token;
    }
    if (data.expires_in) {
      grant.expiresAt = new Date(Date.now() + Number(data.expires_in) * 1000);
    }
    grant.updatedAt = new Date();
  });
  return grant.accessToken;
};

/**
 * REALM 上のグラントから有効なアクセストークンを返す。期限切れならリフレッシュする
 * @param {RealmOAuthGrant} grant
 * @param {{ forceRefresh?: boolean }} [opts]
 * @returns {Promise<string | null>}
 */
export const getValidAccessToken = async (grant, opts = {}) => {
  if (!opts.forceRefresh && isAccessTokenValid(grant)) {
    return grant.accessToken;
  }
  if (grant.refreshToken) {
    return refreshGrantToken(grant);
  }
  return opts.forceRefresh ? null : (grant.accessToken ?? null);
};

/**
 * @param {any} err
 * @returns {boolean}
 */
export const isInvalidGrantError = (err) => err?.response?.data?.error === 'invalid_grant';
