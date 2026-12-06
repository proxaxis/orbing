// ストア用: タブレット + デスクトップのスクリーンショット (X-Orbit-Session ヘッダー認証)
import { chromium } from 'playwright';

const BASE = 'https://app.orbing.veruxen.com';
const SID = process.env.ORBIT_SID;
const OUT = '/home/ubuntu/orbing/docs/store';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const SHOTS = [
  { name: 'screenshot-tablet.png',  vp: { width: 900, height: 1600 }, mobile: true },
  { name: 'screenshot-desktop.png', vp: { width: 1920, height: 1080 }, mobile: false },
];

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
  await page.goto(`${BASE}/`, { waitUntil: 'networkidle', timeout: 90_000 });
  await page.waitForSelector('.home-zone', { timeout: 60_000 });
  await page.evaluate(() => document.fonts?.ready).catch(() => {});
  await sleep(3500);
  await page.screenshot({ path: `${OUT}/${shot.name}` });
  console.log('saved', shot.name);
  await ctx.close();
}
await browser.close();
