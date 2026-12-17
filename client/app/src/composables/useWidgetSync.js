/**
 * Android ホーム画面ウィジェットへのデータ同期コンポーザブル。
 * ネイティブ側の WidgetBridge プラグインに「範囲内のイベント + 天気予報」の JSON を渡し、
 * ウィジェット (RemoteViews) が SharedPreferences 経由で読み出す。
 * Web/iOS 環境では何もしない。
 */
import { watch } from 'vue';
import { registerPlugin, Capacitor } from '@capacitor/core';
import { App } from '@capacitor/app';
import dayjs from '@/services/dayjs.js';
import { getStoredEvents } from '@/services/event-offline.js';
import { getEventColorStyle } from '@/services/google-calendar-colors.js';
import { useEventStore } from '@/stores/event.js';
import { useWeather } from '@/composables/useWeather.js';

const WidgetBridge = registerPlugin('WidgetBridge');

/** ウィジェットへ送るイベント日付範囲（前後月ナビで見える範囲をカバー） */
const RANGE_PAST_DAYS = 62;
const RANGE_FUTURE_DAYS = 75;
const MAX_EVENTS = 600;

/**
 * ネイティブ Android 環境かどうか
 * @returns {boolean}
 */
function isNativeAndroid() {
  return Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
}

/**
 * 指定日に重なるイベントを日ごとのエントリへ展開する。
 * 複数日にまたがる予定は各日に 1 エントリずつ作る（月グリッドのチップ表示に合わせる）。
 * @param {HandyCalendarEvent} evt イベント
 * @param {import('dayjs').Dayjs} rangeStart 範囲開始
 * @param {import('dayjs').Dayjs} rangeEnd 範囲終了（この日を含まない）
 * @returns {Array<{date: string, time: string, title: string, color: string, allDay: boolean, icon: string}>}
 */
function expandEvent(evt, rangeStart, rangeEnd) {
  const start = evt.startDateTime.startOf('day');
  // 終了が 0:00 ちょうどの終日予定は最終日を含めない（Google 流儀）
  const end = evt.endDateTime.isSame(evt.endDateTime.startOf('day')) ? evt.endDateTime.startOf('day') : evt.endDateTime.startOf('day').add(1, 'day');
  const from = start.isBefore(rangeStart) ? rangeStart : start;
  const to = end.isAfter(rangeEnd) ? rangeEnd : end;
  const color = getEventColorStyle(evt).backgroundColor;
  const out = [];
  for (let d = from; d.isBefore(to); d = d.add(1, 'day')) {
    out.push({
      date: d.format('YYYY-MM-DD'),
      time: evt.isAllDay ? '' : evt.startDateTime.format('HH:mm'),
      title: evt.summary ?? '',
      color,
      allDay: evt.isAllDay,
      icon: evt.icon ?? '',
      eid: evt.id ?? '',
      cid: evt.calendarId ?? '',
    });
    if (out.length >= MAX_EVENTS) break;
  }
  return out;
}

/**
 * ウィジェット用ペイロードを組み立ててネイティブへ送信する。
 * イベント同期後・天気取得後・起動時に呼ばれる想定。
 * @param {Record<string, {icon: string, text: string, max: number, min: number}>} forecastByDate 天気予報マップ
 * @returns {Promise<void>}
 */
export async function syncWidgetData(forecastByDate = {}) {
  if (!isNativeAndroid()) return;
  try {
    const today = dayjs().startOf('day');
    const rangeStart = today.subtract(RANGE_PAST_DAYS, 'day');
    const rangeEnd = today.add(RANGE_FUTURE_DAYS + 1, 'day');
    const stored = await getStoredEvents();
    const events = [];
    for (const evt of stored) {
      if (!evt.startDateTime || !evt.endDateTime) continue;
      if (!evt.startDateTime.isBefore(rangeEnd) || !evt.endDateTime.isAfter(rangeStart)) continue;
      events.push(...expandEvent(evt, rangeStart, rangeEnd));
      if (events.length >= MAX_EVENTS) break;
    }
    await WidgetBridge.sync({
      json: JSON.stringify({ generatedAt: Date.now(), weather: forecastByDate, events }),
    });
  } catch (error) {
    console.warn('Widget sync failed.', error);
  }
}

/**
 * ウィジェット発のディープリンク (com.veruxen.orbing.app://event?eid=..&cid=..) を開く。
 * 予定タップでイベント詳細画面へ遷移する。該当リンクなら true を返す
 * @param {import('vue-router').Router} router Vue Router インスタンス
 * @param {string|undefined} url ディープリンク URL
 * @returns {boolean}
 */
export function openWidgetDeepLink(router, url) {
  try {
    const parsed = new URL(url ?? '');
    if (parsed.protocol !== 'com.veruxen.orbing.app:' || parsed.hostname !== 'event') return false;
    const eid = parsed.searchParams.get('eid');
    const cid = parsed.searchParams.get('cid');
    if (!eid || !cid) return false;
    router.push({ name: 'EventDetail', query: { eid, cid } });
    return true;
  } catch {
    return false;
  }
}

/** 初期化済みフラグ */
let initialized = false;
/** 連続した変更をまとめるデバウンスタイマー */
let debounceTimer = null;

/**
 * ウィジェット同期を開始する。アプリ起動時に一度だけ呼ぶ。
 * 予定の変更（eventsVersion）・天気予報の更新・フォアグラウンド復帰を監視し、
 * デバウンスして WidgetBridge へ送信する。
 * @returns {void}
 */
export function initWidgetSync() {
  if (initialized || !isNativeAndroid()) return;
  initialized = true;
  const eventStore = useEventStore();
  const { forecastByDate } = useWeather();

  const schedule = () => {
    if (debounceTimer) clearTimeout(debounceTimer);
    debounceTimer = setTimeout(() => void syncWidgetData(forecastByDate.value), 1500);
  };
  watch(() => eventStore.eventsVersion, schedule);
  watch(forecastByDate, schedule, { deep: true });
  void App.addListener('appStateChange', ({ isActive }) => {
    if (isActive) schedule();
  });
  // 起動時に保存済みデータを一度送る（イベント読み込みは非同期のため遅延実行）
  debounceTimer = setTimeout(() => void syncWidgetData(forecastByDate.value), 5000);
}
