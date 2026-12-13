/**
 * Open-Meteo による天気予報の取得（API キー不要の無償サービス）。
 * 地名文字列をジオコーディングで座標に解決し、向こう 7 日分の
 * 日別予報（WMO 天気コード）を返す。
 * Vue/Pinia 非依存の純粋モジュール。
 */

const GEOCODING_URL = 'https://geocoding-api.open-meteo.com/v1/search';
const FORECAST_URL = 'https://api.open-meteo.com/v1/forecast';
/** 予報の取得日数（今日を含む向こう 1 週間） */
export const WEATHER_FORECAST_DAYS = 7;

/**
 * @typedef {Object} DailyForecast
 * @property {number} code WMO 天気コード
 */

/**
 * @typedef {Object} GeoLocation
 * @property {number} latitude 緯度
 * @property {number} longitude 経度
 * @property {string} label 表示用の地名ラベル
 */

/**
 * WMO 天気コードを components/icons のアイコン名に変換する
 * @param {number} code WMO weather code
 * @returns {string} アイコン名（IconSun など）
 */
export function weatherIconName(code) {
  if (code === 0) return 'IconSun';
  if (code === 1 || code === 2) return 'IconCloudSun';
  if (code === 3) return 'IconCloud';
  if (code === 45 || code === 48) return 'IconSmog';
  if (code >= 95) return 'IconCloudBolt';
  if ((code >= 71 && code <= 77) || code === 85 || code === 86) return 'IconSnowflake';
  if (code === 65 || code === 66 || code === 67 || code === 81 || code === 82) return 'IconCloudShowersHeavy';
  return 'IconCloudRain';
}

/**
 * 地名文字列を座標へ解決する（日本語名は "東京都港区" のような入力を想定）
 * @param {string} name 地名
 * @returns {Promise<GeoLocation|null>} 先頭一致の結果。見つからなければ null
 */
export async function geocodeLocation(name) {
  const results = await suggestLocations(name, 1);
  return results[0] ?? null;
}

/**
 * 地名の候補一覧を返す（設定画面のサジェスト表示用）
 * @param {string} name 地名の一部
 * @param {number} [count] 最大件数
 * @returns {Promise<GeoLocation[]>}
 */
export async function suggestLocations(name, count = 5) {
  const query = String(name ?? '').trim();
  if (!query) return [];
  const url = `${GEOCODING_URL}?name=${encodeURIComponent(query)}&count=${count}&language=ja&format=json`;
  const res = await fetch(url);
  if (!res.ok) return [];
  const data = await res.json();
  return (data?.results ?? []).map((hit) => ({
    latitude: hit.latitude,
    longitude: hit.longitude,
    label: [hit.name, hit.admin1, hit.country].filter(Boolean).join(' '),
  }));
}

/**
 * 座標の向こう 7 日分の日別予報を取得する
 * @param {number} latitude 緯度
 * @param {number} longitude 経度
 * @returns {Promise<Record<string, DailyForecast>>} 日付キー (YYYY-MM-DD) → 予報
 */
export async function fetchDailyForecast(latitude, longitude) {
  const params = new URLSearchParams({
    latitude: String(latitude),
    longitude: String(longitude),
    daily: 'weather_code',
    timezone: 'Asia/Tokyo',
    forecast_days: String(WEATHER_FORECAST_DAYS),
  });
  const res = await fetch(`${FORECAST_URL}?${params}`);
  if (!res.ok) throw new Error(`Weather forecast fetch failed: ${res.status}`);
  const data = await res.json();
  const daily = data?.daily;
  /** @type {Record<string, DailyForecast>} */
  const days = {};
  (daily?.time ?? []).forEach((date, index) => {
    const code = Number(daily.weather_code?.[index]);
    if (!Number.isFinite(code)) return;
    days[date] = { code };
  });
  return days;
}
