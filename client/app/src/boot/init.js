import { defineBoot } from '#q-app';
import { registerServiceWorker } from '@/composables/useCache.js';
import { initAnalytics } from '@/services/analytics.js';
import { isNativeApp, handleNativeDeepLink } from '@/services/native-session.js';
import router from '@/router/index.js';

/**
 * アプリ起動時の初期化。
 * - アクセス解析(GTM/GA4, 未設定時は no-op)
 * - バックグラウンド処理(通知・オフラインキュー・共有同期)を担う Service Worker の登録
 *   (ネイティブでは SW が使えないためスキップ)
 * - ネイティブでは OAuth コールバックのディープリンク (me.proxaxis.orbit://) を
 *   受け取ってセッションを保存し /authorized へ遷移する
 */
export default defineBoot(() => {
  initAnalytics();

  if (!isNativeApp()) {
    registerServiceWorker();
    return;
  }

  const routeDeepLink = (url) => {
    const route = handleNativeDeepLink(url);
    if (route) router.push(route);
  };
  const appPlugin = globalThis.Capacitor?.Plugins?.App;
  appPlugin?.addListener?.('appUrlOpen', ({ url }) => routeDeepLink(url));
  // アプリ未起動状態からのディープリンク起動では launch URL として渡る
  appPlugin
    ?.getLaunchUrl?.()
    .then((res) => res?.url && routeDeepLink(res.url))
    .catch(() => {});
});
