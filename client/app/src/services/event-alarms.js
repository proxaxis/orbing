/**
 * 予定に紐づくアラームのモデル・スケジュール生成を担う純粋モジュール。
 * 通知パイプライン（useNotifications）へ載せるエントリをここで組み立てる。
 * Vue / Pinia に依存しないため Service Worker からも参照できる。
 */
import { CACHE_KEYS, readCache, writeCache } from '@/composables/useCache.js';

/** @readonly @enum {string} アラームの鳴動モード */
export const ALARM_MODES = Object.freeze({
  /** 音と振動 */
  SOUND_VIBRATE: 'sound-vibrate',
  /** 音のみ */
  SOUND: 'sound',
  /** 振動のみ */
  VIBRATE: 'vibrate',
});

/** @type {readonly string[]} 有効な鳴動モード一覧 */
export const ALARM_MODE_VALUES = Object.freeze(Object.values(ALARM_MODES));

/** @type {Record<string, string>} モード → 表示ラベル */
export const ALARM_MODE_LABELS = Object.freeze({
  [ALARM_MODES.SOUND_VIBRATE]: '音と振動',
  [ALARM_MODES.SOUND]: '音',
  [ALARM_MODES.VIBRATE]: '振動',
});

/** @type {number} アラームの最大分数（Google Calendar のリマインダー上限に合わせる） */
export const MAX_ALARM_MINUTES = 40320;

/**
 * @typedef {Object} EventAlarm
 * @property {string} id アラーム ID
 * @property {string} calendarId 紐づくイベントのカレンダー ID
 * @property {string} eventId 紐づくイベント ID
 * @property {number} minutes 開始何分前に鳴らすか
 * @property {string} mode 鳴動モード（ALARM_MODES の値）
 * @property {boolean} enabled 有効かどうか
 * @property {string} createdAt 作成日時（ISO）
 */

/**
 * アラーム 1 件を正規化する。不正な値は既定値へ寄せ、修復不能なら null を返す。
 * @param {any} alarm 保存データ
 * @returns {EventAlarm|null} 正規化したアラーム（無効なら null）
 */
export function normalizeAlarm(alarm) {
  if (!alarm || typeof alarm !== 'object') return null;
  if (typeof alarm.calendarId !== 'string' || !alarm.calendarId) return null;
  if (typeof alarm.eventId !== 'string' || !alarm.eventId) return null;
  const minutes = Number(alarm.minutes);
  return {
    id: typeof alarm.id === 'string' && alarm.id ? alarm.id : `alarm-${globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`}`,
    calendarId: alarm.calendarId,
    eventId: alarm.eventId,
    minutes: Number.isFinite(minutes) ? Math.min(MAX_ALARM_MINUTES, Math.max(0, Math.floor(minutes))) : 30,
    mode: ALARM_MODE_VALUES.includes(alarm.mode) ? alarm.mode : ALARM_MODES.SOUND_VIBRATE,
    enabled: alarm.enabled !== false,
    createdAt: typeof alarm.createdAt === 'string' ? alarm.createdAt : '',
  };
}

/**
 * 保存済みアラーム一覧を正規化して返す（不正エントリは除外）
 * @param {any} alarms 保存データ
 * @returns {EventAlarm[]}
 */
export function normalizeAlarms(alarms) {
  return (Array.isArray(alarms) ? alarms : []).map(normalizeAlarm).filter(Boolean);
}

/**
 * 通知スケジュール・通知済み管理に使うアラームキー。
 * 先頭に鳴動モードを含めることで、OS の通知チャンネル振り分けがキーだけで判定できる。
 * @param {EventAlarm} alarm アラーム
 * @param {number} occurrenceUnix 発生回の開始 Unix 時刻
 * @returns {string}
 */
export function alarmScheduleKey(alarm, occurrenceUnix) {
  return `alarm|${alarm.mode}|${alarm.id}|${occurrenceUnix}`;
}

/**
 * キーがアラーム通知のものか判定する
 * @param {string} key 通知キー
 * @returns {boolean}
 */
export function isAlarmKey(key) {
  return typeof key === 'string' && key.startsWith('alarm|');
}

/**
 * キーに含まれる鳴動モードを取り出す
 * @param {string} key アラームキー
 * @returns {string|null} 鳴動モード（ALARM_MODES の値。アラームキーでなければ null）
 */
export function alarmModeOfKey(key) {
  if (!isAlarmKey(key)) return null;
  const mode = key.split('|')[1] ?? '';
  return ALARM_MODE_VALUES.includes(mode) ? mode : null;
}

/** @type {((entry: any) => void)|null} アラーム発火時の鳴動ハンドラ（アプリ起動中の音・振動。useAlarms が登録する） */
let alarmRingHandler = null;

/**
 * アラーム発火時の鳴動ハンドラを登録する。
 * useNotifications → useAlarms の循環参照を避けるため、純粋モジュール側で受け口を持つ。
 * @param {(entry: any) => void} handler 鳴動開始ハンドラ
 * @returns {void}
 */
export function setAlarmRingHandler(handler) {
  alarmRingHandler = handler;
}

/**
 * 登録済みの鳴動ハンドラへアラーム発火を通知する。未登録時は何もしない
 * @param {any} entry アラームエントリ
 * @returns {void}
 */
export function dispatchAlarmRing(entry) {
  alarmRingHandler?.(entry);
}

/**
 * オフライン作成イベントがサーバ発行 ID へ差し替わった際にアラームの紐づきを追従する。
 * ページ側・Service Worker の両方から呼べるよう IndexedDB を直接読み書きする。
 * @param {string} calendarId カレンダー ID
 * @param {string} oldEventId 差し替え前のイベント ID（ローカル ID）
 * @param {string} newEventId 差し替え後のイベント ID（サーバ発行 ID）
 * @returns {Promise<boolean>} 書き換えたアラームがあれば true
 */
export async function remapStoredAlarmsEventId(calendarId, oldEventId, newEventId) {
  if (!calendarId || !oldEventId || !newEventId || oldEventId === newEventId) return false;
  const alarms = normalizeAlarms(await readCache(CACHE_KEYS.ALARMS, []));
  let changed = false;
  const next = alarms.map((alarm) => {
    if (alarm.calendarId !== calendarId || alarm.eventId !== oldEventId) return alarm;
    changed = true;
    return { ...alarm, eventId: newEventId };
  });
  if (changed) await writeCache(CACHE_KEYS.ALARMS, next);
  return changed;
}

/**
 * スキャン窓内に発火するアラームの通知エントリ一覧を組み立てる。
 * 繰り返しイベントは occurrenceStarts で展開し、発生回ごとにエントリを作る。
 * @param {EventAlarm[]} alarms アラーム一覧
 * @param {any[]} storedEvents 保存済みイベント一覧
 * @param {Dayjs} windowStart スキャン開始
 * @param {Dayjs} windowEnd スキャン終了
 * @param {(evt: any, windowStart: Dayjs, windowEnd: Dayjs) => Dayjs[]} occurrenceStarts 発生回展開関数
 * @returns {Array<{key: string, fireAt: number, start: number, eid: string, cid: string, summary: string, icon: string|null, minutes: number, alarmId: string, mode: string}>}
 */
export function collectAlarmEntries(alarms, storedEvents, windowStart, windowEnd, occurrenceStarts) {
  const eventByKey = new Map();
  for (const evt of Array.isArray(storedEvents) ? storedEvents : []) {
    if (evt?.id && evt?.calendarId) eventByKey.set(`${evt.calendarId}:${evt.id}`, evt);
  }
  /** @type {Array<{key: string, fireAt: number, start: number, eid: string, cid: string, summary: string, icon: string|null, minutes: number, alarmId: string, mode: string}>} */
  const entries = [];
  for (const alarm of normalizeAlarms(alarms)) {
    if (!alarm.enabled) continue;
    const evt = eventByKey.get(`${alarm.calendarId}:${alarm.eventId}`);
    if (!evt) continue;
    for (const start of occurrenceStarts(evt, windowStart, windowEnd)) {
      const fireAt = start.subtract(alarm.minutes, 'minute');
      const summary = evt.summary ?? evt.raw?.summary ?? '';
      entries.push({
        key: alarmScheduleKey(alarm, start.unix()),
        fireAt: fireAt.valueOf(),
        start: start.valueOf(),
        eid: evt.id,
        cid: evt.calendarId,
        summary,
        icon: evt.icon ?? null,
        // 通知タイトルはアラームと分かるようにベル付きで生成しておく
        title: `⏰ ${evt.icon ?? ''} ${summary || '予定'}`.trim(),
        minutes: alarm.minutes,
        alarmId: alarm.id,
        mode: alarm.mode,
      });
    }
  }
  return entries;
}
