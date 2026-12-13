/**
 * カレンダー日付セルに表示する 1 週間分の天気予報のコンポーザブル。
 * 個人設定の "天気の場所" (weatherLocation) を Open-Meteo で座標解決し、
 * 日別予報を取得して日付キーで引けるようにする。
 * 座標 (weatherCoords) が設定されている場合はジオコーディングをスキップする。
 * 更新タイミングは「起動時」と「日付が変わったとき」（1 分ごとの時計チェック
 * とフォアグラウンド復帰で日付変化を検知）。取得結果は IndexedDB に保存し、
 * オフライン起動時にも前回の予報を表示できるようにする。
 */
import { ref, watch } from 'vue';
import dayjs from '@/services/dayjs.js';
import { geocodeLocation, fetchDailyForecast, weatherIconName, weatherText } from '@/services/weather.js';
import { CACHE_KEYS, readCache, writeCache } from '@/composables/useCache.js';
import { useUserStore } from '@/stores/user.js';

/** @type {import('vue').Ref<Record<string, {icon: string, text: string, max: number, min: number}>>} 日付キー → 予報 */
const forecastByDate = ref({});
/** @type {import('vue').Ref<boolean>} 予報取得中フラグ */
const isLoading = ref(false);
/** @type {import('vue').Ref<string>} 解決できなかった地名（設定画面の警告表示用） */
const resolveError = ref('');
/** @type {import('vue').Ref<string>} 座標解決済みの地名ラベル */
const resolvedLabel = ref('');
/** 座標解決結果のキャッシュ（同じ地名でジオコーディングを繰り返さない） */
let resolvedLocation = null;
/** 日付変更検知の基準日 */
let lastCheckedDate = dayjs().format('YYYY-MM-DD');
let dateCheckTimer = null;
let stopLocationWatch = null;
let initialized = false;

/**
 * 場所設定から座標情報を解決する。座標が明示されていればそのまま使い、
 * なければ地名をジオコーディングする
 * @param {string} location 場所の名前
 * @param {{latitude: number, longitude: number}|null} coords 明示座標
 * @returns {Promise<{latitude: number, longitude: number, label: string}|null>}
 */
async function resolveLocation(location, coords) {
  if (coords && Number.isFinite(coords.latitude) && Number.isFinite(coords.longitude)) {
    return { latitude: coords.latitude, longitude: coords.longitude, label: location };
  }
  return geocodeLocation(location);
}

/**
 * 天気予報の取得とキャッシュ書き戻しを行う。場所未設定なら予報を空にする
 * @returns {Promise<void>}
 */
async function refreshWeather() {
  const userStore = useUserStore();
  const location = String(userStore.weatherLocation ?? '').trim();
  if (!location) {
    forecastByDate.value = {};
    resolvedLabel.value = '';
    resolveError.value = '';
    resolvedLocation = null;
    await writeCache(CACHE_KEYS.WEATHER, null);
    return;
  }
  if (isLoading.value) return;
  isLoading.value = true;
  try {
    const coords = userStore.weatherCoords;
    const locationKey = coords ? `geo:${coords.latitude},${coords.longitude}` : `name:${location}`;
    if (!resolvedLocation || resolvedLocation.query !== locationKey) {
      const geo = await resolveLocation(location, coords);
      resolvedLocation = geo ? { ...geo, query: locationKey } : null;
      resolveError.value = resolvedLocation ? '' : `場所 "${location}" が見つかりませんでした`;
    }
    if (!resolvedLocation) return;
    resolvedLabel.value = resolvedLocation.label;
    const days = await fetchDailyForecast(resolvedLocation.latitude, resolvedLocation.longitude);
    forecastByDate.value = Object.fromEntries(Object.entries(days).map(([date, day]) => [date, { icon: weatherIconName(day.code), text: weatherText(day.code), max: day.max, min: day.min }]));
    resolveError.value = '';
    await writeCache(CACHE_KEYS.WEATHER, { location, coords: userStore.weatherCoords, resolvedLocation, days: forecastByDate.value });
  } catch (error) {
    console.warn('Weather forecast refresh failed.', error);
  } finally {
    isLoading.value = false;
  }
}

/**
 * 起動時の初期化。キャッシュ済み予報の復元・更新・日付変更監視を開始する。
 * 多重起動を防ぐため 1 度だけ呼ぶ想定
 * @returns {Promise<void>}
 */
async function initWeather() {
  if (initialized) return;
  initialized = true;
  const userStore = useUserStore();
  // 前回の予報と座標を復元して即時表示（オフラインでも残る）
  const cached = await readCache(CACHE_KEYS.WEATHER, null);
  const sameCoords = (cached?.coords ?? null) === null ? userStore.weatherCoords === null : cached.coords?.latitude === userStore.weatherCoords?.latitude && cached.coords?.longitude === userStore.weatherCoords?.longitude;
  if (cached?.days && cached?.location === userStore.weatherLocation && sameCoords) {
    forecastByDate.value = cached.days;
    resolvedLocation = cached.resolvedLocation ?? null;
    resolvedLabel.value = cached.resolvedLocation?.label ?? '';
  }
  void refreshWeather();
  // "日付変更時" の更新。アプリが開きっぱなしでも日をまたぐと取り直す
  const checkDate = () => {
    const today = dayjs().format('YYYY-MM-DD');
    if (today === lastCheckedDate) return;
    lastCheckedDate = today;
    void refreshWeather();
  };
  dateCheckTimer = window.setInterval(checkDate, 60_000);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') checkDate();
  });
  // 設定で場所が変わったら取り直す
  stopLocationWatch = watch(
    () => [userStore.weatherLocation, userStore.weatherCoords],
    () => void refreshWeather(),
  );
}

export function useWeather() {
  /**
   * 指定日の予報を返す（予報期間外や未設定なら null）
   * @param {Dayjs|string} date 対象日
   * @returns {{icon: string, text: string, max: number, min: number}|null}
   */
  function weatherForDate(date) {
    const key = dayjs(date).format('YYYY-MM-DD');
    return forecastByDate.value[key] ?? null;
  }

  return {
    forecastByDate,
    isLoading,
    resolveError,
    resolvedLabel,
    weatherForDate,
    refreshWeather,
    initWeather,
  };
}
