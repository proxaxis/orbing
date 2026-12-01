import { defineBoot } from '#q-app';
import { registerServiceWorker } from '@/composables/useCache.js';
import { initAnalytics } from '@/services/analytics.js';
import { isNativeApp, handleNativeDeepLink } from '@/services/native-session.js';

/**
 * アプリ起動時の初期化。
 * - アクセス解析(GTM/GA4, 未設定時は no-op)
 * - バックグラウンド処理(通知・オフラインキュー・共有同期)を担う Service Worker の登録
 *   (ネイティブでは SW が使えないためスキップ)
 * - ネイティブでは OAuth コールバックのディープリンク (com.veruxen.orbing.app://) を
 *   受け取ってセッションを保存する。Web はログイン後にページ全体が再読込される
 *   ため bootstrap が認証済み状態で走るが、ネイティブは起動済みアプリへ戻るだけなので
 *   同じく再読込して bootstrap をやり直す
 */
export default defineBoot(async () => {
  initAnalytics();

  if (!isNativeApp()) {
    registerServiceWorker();
    return;
  }

  const appPlugin = globalThis.Capacitor?.Plugins?.App;
  appPlugin?.addListener?.('appUrlOpen', ({ url }) => {
    const route = handleNativeDeepLink(url);
    if (!route) return;
    const t = route.query?.t;
    location.hash = `#${route.path}${t ? `?t=${t}` : ''}`;
    location.reload();
  });
  // ディープリンクでのコールドスタートはセッション ID の保存だけ行い、
  // 以降は通常の起動シーケンス(認証済み bootstrap)に任せる
  const res = await appPlugin?.getLaunchUrl?.().catch(() => null);
  if (res?.url) handleNativeDeepLink(res.url);
});
