// ストア用: タブレット + デスクトップのスクリーンショット (X-Orbit-Session ヘッダー認証)
// 使い方: ORBIT_SID=<セッションID> node tools/store-shots.mjs
import { chromium } from 'playwright';

const BASE = 'https://app.orbing.veruxen.com';
const SID = process.env.ORBIT_SID;
const OUT = '/home/ubuntu/orbing/docs/store';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const TABLET = { width: 900, height: 1600 };
const DESKTOP = { width: 1920, height: 1080 };

/** ショット定義: 同じコンテキスト内で順に操作して撮る */
const SHOTS = [
  {
    name: 'screenshot-tablet.png',
    vp: TABLET, mobile: true,
    run: async (page) => {
      await page.goto(`${BASE}/`, { waitUntil: 'networkidle', timeout: 90_000 });
      await page.waitForSelector('.home-zone', { timeout: 60_000 });
      await settle(page);
    },
  },
  {
    name: 'screenshot-desktop-1.png',
    vp: DESKTOP, mobile: false,
    run: async (page) => {
      await page.goto(`${BASE}/`, { waitUntil: 'networkidle', timeout: 90_000 });
      await page.waitForSelector('.home-zone', { timeout: 60_000 });
      await settle(page);
    },
  },
  {
    name: 'screenshot-desktop-2.png',
    vp: DESKTOP, mobile: false,
    run: async (page) => {
      // イベント詳細 (中央ペインのイベントバーをクリック)
      await page.goto(`${BASE}/`, { waitUntil: 'networkidle', timeout: 90_000 });
      await page.waitForSelector('.event-bar', { timeout: 60_000 });
      await settle(page, 1500);
      await page.click('.event-bar');
      await settle(page, 2500);
    },
  },
  {
    name: 'screenshot-desktop-3.png',
    vp: DESKTOP, mobile: false,
    run: async (page) => {
      // 予定の新規作成フォーム
      await page.goto(`${BASE}/evt/new`, { waitUntil: 'networkidle', timeout: 90_000 });
      await settle(page, 2500);
    },
  },
  {
    name: 'screenshot-desktop-4.png',
    vp: DESKTOP, mobile: false,
    run: async (page) => {
      // 検索画面 (キーワード入力して結果表示)
      await page.goto(`${BASE}/evt/search`, { waitUntil: 'networkidle', timeout: 90_000 });
      await page.waitForSelector('input[type="search"]', { timeout: 30_000 });
      await page.fill('input[type="search"]', 'クライアント');
      await page.click('[aria-label="検索"]');
      await page.waitForSelector('.search-results', { timeout: 60_000 });
      await settle(page, 2000);
    },
  },
];

async function settle(page, extra = 2000) {
  await page.evaluate(() => document.fonts?.ready).catch(() => {});
  await sleep(extra);
}

const browser = await chromium.launch({ args: ['--lang=ja-JP'] });
for (const shot of SHOTS) {
  const ctx = await browser.newContext({
    viewport: shot.vp,
    hasTouch: shot.mobile,
    isMobile: shot.mobile,
    locale: 'ja-JP',
    extraHTTPHeaders: { 'X-Orbit-Session': SID, 'Accept-Language': 'ja-JP,ja;q=0.9' },
  });
  const page = await ctx.newPage();
  try {
    await shot.run(page);
    await page.screenshot({ path: `${OUT}/${shot.name}` });
    console.log('saved', shot.name);
  } catch (err) {
    console.error(`FAILED ${shot.name}: ${err.message}`);
    await page.screenshot({ path: `${OUT}/fail-${shot.name}` }).catch(() => {});
  }
  await ctx.close();
}
await browser.close();
