/**
 * 予定に紐づくアラームの CRUD・永続化・鳴動を担うコンポーザブル。
 * スケジュール自体は useNotifications の通知パイプラインに統合され、
 * このモジュールはアラーム一覧の管理とアプリ起動中の鳴動（音・振動）を担う。
 */
import { ref } from 'vue';
import dayjs from '@/services/dayjs.js';
import { CACHE_KEYS, readCache, writeCache } from '@/composables/useCache.js';
import { ALARM_MODES, normalizeAlarm, normalizeAlarms, setAlarmRingHandler } from '@/services/event-alarms.js';
import { rescheduleNotifications } from '@/composables/useNotifications.js';

/** @type {Ref<import('@/services/event-alarms.js').EventAlarm[]>} 登録済みアラーム一覧（アプリ内共有） */
const alarms = ref([]);

/** @type {Ref<{key: string, eid: string, cid: string, summary: string, mode: string, start: number}|null>} 現在鳴動中のアラーム */
const ringingAlarm = ref(null);

/** @type {boolean} 初期化済みフラグ */
let initialized = false;

/** @type {AudioContext|null} 鳴動中の WebAudio コンテキスト */
let audioContext = null;
/** @type {OscillatorNode|null} 鳴動中のオシレータ */
let oscillator = null;
/** @type {GainNode|null} 音量制御ノード */
let gainNode = null;
/** @type {number|null} 音パターンの繰り返しタイマー */
let soundTimer = null;
/** @type {number|null} 振動パターンの繰り返しタイマー */
let vibrateTimer = null;

/**
 * アラーム一覧をキャッシュから読み込んで共有状態へ反映する
 * @returns {Promise<import('@/services/event-alarms.js').EventAlarm[]>}
 */
async function loadAlarms() {
  alarms.value = normalizeAlarms(await readCache(CACHE_KEYS.ALARMS, []));
  return alarms.value;
}

/**
 * アラーム一覧をキャッシュへ保存し、通知スケジュールを組み直す
 * @param {import('@/services/event-alarms.js').EventAlarm[]} next 保存する一覧
 * @returns {Promise<void>}
 */
async function persistAlarms(next) {
  alarms.value = next;
  await writeCache(CACHE_KEYS.ALARMS, next);
  // スケジュールがイベント変更では更新されないため、アラーム変更ごとに明示的に組み直す
  void rescheduleNotifications();
}

/**
 * アラームを追加する
 * @param {{calendarId: string, eventId: string, minutes: number, mode: string}} input アラームの設定
 * @returns {Promise<import('@/services/event-alarms.js').EventAlarm>}
 */
async function addAlarm(input) {
  const alarm = normalizeAlarm({ ...input, enabled: true, createdAt: dayjs().toISOString() });
  if (!alarm) throw new Error('アラームを登録できませんでした');
  await persistAlarms([...alarms.value, alarm]);
  return alarm;
}

/**
 * アラームを削除する
 * @param {string} alarmId アラーム ID
 * @returns {Promise<void>}
 */
async function removeAlarm(alarmId) {
  await persistAlarms(alarms.value.filter((alarm) => alarm.id !== alarmId));
}

/**
 * アラームの有効/無効を切り替える
 * @param {string} alarmId アラーム ID
 * @param {boolean} enabled 有効にするか
 * @returns {Promise<void>}
 */
async function setAlarmEnabled(alarmId, enabled) {
  await persistAlarms(alarms.value.map((alarm) => (alarm.id === alarmId ? { ...alarm, enabled } : alarm)));
}

/**
 * アラームの設定値（タイミング・鳴動モードなど）を更新する
 * @param {string} alarmId アラーム ID
 * @param {Partial<import('@/services/event-alarms.js').EventAlarm>} patch 更新内容
 * @returns {Promise<void>}
 */
async function updateAlarm(alarmId, patch) {
  await persistAlarms(alarms.value.map((alarm) => (alarm.id === alarmId ? { ...alarm, ...patch, id: alarm.id } : alarm)));
}

/**
 * イベントに紐づくアラーム一覧をフォームの入力内容で置き換える。
 * 既存行は ID を維持し、削除された行は取り除く。イベント保存と同じタイミングで呼ぶ。
 * @param {string} calendarId カレンダー ID
 * @param {string} eventId イベント ID
 * @param {Array<{id?: string, minutes: number, mode: string, enabled?: boolean, createdAt?: string}>} rows フォームの入力行
 * @returns {Promise<void>}
 */
async function saveEventAlarms(calendarId, eventId, rows) {
  const others = alarms.value.filter((alarm) => alarm.calendarId !== calendarId || alarm.eventId !== eventId);
  const rebuilt = (Array.isArray(rows) ? rows : [])
    .map((row) =>
      normalizeAlarm({
        id: typeof row?.id === 'string' ? row.id : '',
        calendarId,
        eventId,
        minutes: row?.minutes,
        mode: row?.mode,
        enabled: row?.enabled !== false,
        createdAt: typeof row?.createdAt === 'string' && row.createdAt ? row.createdAt : dayjs().toISOString(),
      }),
    )
    .filter(Boolean);
  await persistAlarms([...others, ...rebuilt]);
}

/**
 * 指定イベントに紐づくアラーム一覧を返す
 * @param {string} calendarId カレンダー ID
 * @param {string} eventId イベント ID
 * @returns {import('@/services/event-alarms.js').EventAlarm[]}
 */
function alarmsForEvent(calendarId, eventId) {
  return alarms.value.filter((alarm) => alarm.calendarId === calendarId && alarm.eventId === eventId);
}

/**
 * アラーム音を鳴らし始める。WebAudio のオシレータで繰り返しビープを生成する
 * （外部音声ファイル不要）。ユーザー操作無しでもページ表示中なら再生できる。
 * @returns {void}
 */
function startAlarmSound() {
  try {
    const Ctx = window.AudioContext ?? window.webkitAudioContext;
    if (!Ctx) return;
    audioContext = new Ctx();
    // ユーザー操作履歴によっては suspended で作られるため resume を試みる
    void audioContext.resume?.().catch(() => {});
    oscillator = audioContext.createOscillator();
    gainNode = audioContext.createGain();
    oscillator.type = 'square';
    oscillator.connect(gainNode);
    gainNode.connect(audioContext.destination);
    gainNode.gain.value = 0;
    oscillator.start();
    // 2 音交互のビープ（0.5s on / 0.4s off）
    let high = false;
    const beep = () => {
      if (!oscillator || !gainNode || !audioContext) return;
      high = !high;
      oscillator.frequency.value = high ? 880 : 660;
      gainNode.gain.setValueAtTime(0.16, audioContext.currentTime);
      gainNode.gain.setValueAtTime(0, audioContext.currentTime + 0.5);
    };
    beep();
    soundTimer = window.setInterval(beep, 900);
  } catch (error) {
    console.warn('Alarm sound could not be started.', error);
  }
}

/**
 * 振動パターンを繰り返し再生する（navigator.vibrate は Android でのみ有効。
 * 非対応環境では何もしない）
 * @returns {void}
 */
function startAlarmVibration() {
  try {
    if (typeof navigator.vibrate !== 'function') return;
    const buzz = () => navigator.vibrate([900, 300]);
    buzz();
    vibrateTimer = window.setInterval(buzz, 1200);
  } catch {
    // 振動非対応環境では無視する
  }
}

/** 鳴動中の音・振動を停止する */
function stopAlarmOutputs() {
  if (soundTimer !== null) {
    window.clearInterval(soundTimer);
    soundTimer = null;
  }
  if (vibrateTimer !== null) {
    window.clearInterval(vibrateTimer);
    vibrateTimer = null;
  }
  try {
    oscillator?.stop();
  } catch {
    // 既に停止済みなら無視
  }
  oscillator = null;
  gainNode = null;
  void audioContext?.close().catch(() => {});
  audioContext = null;
  try {
    navigator.vibrate?.(0);
  } catch {
    // 非対応環境では無視する
  }
}

/**
 * アラームの鳴動を開始する（アプリが開いているときの配信用）。
 * モードに応じて音・振動を開始し、鳴動中状態をセットする。
 * @param {{key: string, eid: string, cid: string, summary: string, mode: string, start: number}} entry アラームエントリ
 * @returns {void}
 */
export function startAlarmRing(entry) {
  stopAlarmRing();
  ringingAlarm.value = { key: entry.key, eid: entry.eid, cid: entry.cid, summary: entry.summary, mode: entry.mode, start: entry.start };
  if (entry.mode === ALARM_MODES.SOUND || entry.mode === ALARM_MODES.SOUND_VIBRATE) startAlarmSound();
  if (entry.mode === ALARM_MODES.VIBRATE || entry.mode === ALARM_MODES.SOUND_VIBRATE) startAlarmVibration();
}

/** アラームの鳴動を止めて鳴動中状態を解除する */
export function stopAlarmRing() {
  stopAlarmOutputs();
  ringingAlarm.value = null;
}

/**
 * アラーム機能の初期化。起動時に一度だけ呼ぶ。
 * @returns {Promise<void>}
 */
export async function initAlarms() {
  if (initialized) return;
  initialized = true;
  // 通知パイプラインからの発火通知を受けてアプリ内鳴動を開始する
  setAlarmRingHandler(startAlarmRing);
  await loadAlarms();
}

/**
 * アラーム関連の状態と操作を提供する
 * @returns {Object}
 */
export function useAlarms() {
  return {
    alarms,
    ringingAlarm,
    loadAlarms,
    addAlarm,
    removeAlarm,
    setAlarmEnabled,
    alarmsForEvent,
    updateAlarm,
    saveEventAlarms,
    startAlarmRing,
    stopAlarmRing,
  };
}
