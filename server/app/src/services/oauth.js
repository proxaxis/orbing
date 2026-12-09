/**
 * OAuthGrant のプロバイダ (Google / Microsoft) に応じたトークン操作の振り分け。
 * 呼び出し側は grant.type を意識せず共通関数を使う
 */
import * as google from '@/services/google.js';
import * as microsoft from '@/services/microsoft.js';

/**
 * @param {RealmOAuthGrant | null | undefined} grant
 */
const isMicrosoftGrant = (grant) => grant?.type === 'microsoft';

/**
 * grant のプロバイダに合わせて有効なアクセストークンを返す。期限切れならリフレッシュする
 * @param {RealmOAuthGrant} grant
 * @param {{ forceRefresh?: boolean }} [opts]
 * @returns {Promise<string | null>}
 */
export const getValidAccessToken = (grant, opts = {}) =>
  isMicrosoftGrant(grant) ? microsoft.getValidAccessToken(grant, opts) : google.getValidAccessToken(grant, opts);

/**
 * grant のプロバイダに合わせて invalid_grant 相当のエラーか判定する
 * @param {RealmOAuthGrant} grant
 * @param {any} err
 * @returns {boolean}
 */
export const isInvalidGrantError = (grant, err) =>
  isMicrosoftGrant(grant) ? microsoft.isInvalidGrantError(err) : google.isInvalidGrantError(err);
