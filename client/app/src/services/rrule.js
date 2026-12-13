import dayjs from '@/services/dayjs.js';

/** Google Calendar shared property used for rules that RRULE cannot express. */
export const HOLIDAY_ADJUSTMENT_PROPERTY = 'X-HANDY-HOLIDAY-ADJUSTMENT';

export const WEEKDAYS = [
  { value: 'MO', label: '月' },
  { value: 'TU', label: '火' },
  { value: 'WE', label: '水' },
  { value: 'TH', label: '木' },
  { value: 'FR', label: '金' },
  { value: 'SA', label: '土' },
  { value: 'SU', label: '日' },
];

const FREQUENCIES = new Set(['DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY']);

/** @param {Dayjs} value @returns {string} RRULE 用の日付トークン */
function dateToken(value) {
  const parsed = dayjs(value);
  return parsed.isValid() ? parsed.format('YYYYMMDD') : '';
}

/** @param {*} value @returns {Dayjs|null} 入力値を Dayjs に正規化する */
function normalizeDate(value) {
  if (!value) return '';
  const normalized = String(value).replace(/\D/g, '');
  if (/^\d{8}$/.test(normalized)) return normalized;
  return dateToken(value);
}

/** @param {string[]} values @returns {string[]} */
function uniqueSortedDates(values = []) {
  return [...new Set(values.map(normalizeDate).filter(Boolean))].sort();
}

/**
 * BYMONTHDAY 値を RRULE トークンへ正規化する。
 * 1〜31・月末から数えた負値 (-31〜-1)・カンマ区切りの複数指定はそのまま通し、
 * 単一の範囲外数値は範囲へ丸める（フォームの number 入力から来る値向け）
 * @param {number|string|null|undefined} value 入力値
 * @returns {string} BYMONTHDAY= に続けるトークン（無効なら空文字）
 */
function monthDayToken(value) {
  const raw = String(value ?? '').trim();
  if (!raw) return '';
  const parts = raw.split(',').map((part) => part.trim());
  if (parts.every((part) => Number.isInteger(Number(part)) && Math.abs(Number(part)) >= 1 && Math.abs(Number(part)) <= 31)) {
    return parts.map((part) => String(Number(part))).join(',');
  }
  const n = Math.round(Number(raw));
  if (!Number.isFinite(n) || n === 0) return '';
  return String(Math.max(-31, Math.min(31, n)));
}

/**
 * BYMONTHDAY トークンをフォーム値へ戻す。単一値は数値、複数指定は文字列で保持する
 * @param {string|undefined} token BYMONTHDAY の値
 * @returns {number|string}
 */
function monthDayValue(token) {
  const raw = String(token ?? '').trim();
  if (!raw) return '';
  if (raw.includes(',')) return raw;
  const n = Number(raw);
  return Number.isInteger(n) && n !== 0 ? n : '';
}

/**
 * Build the Google Calendar recurrence array from UI values.
 * @param {{frequency: string, interval?: number|string, weekdays?: string[], weekdayOrdinal?: number|string, monthDay?: number|string, month?: number|string, count?: number|string, until?: string, exclusions?: string[], holidayAdjustment?: string, isAllDay?: boolean, timeZone?: string, startDateTime?: unknown}} settings
 * @returns {{recurrence?: string[], shared: Record<string, string>}}
 */
export function buildRecurrence(settings) {
  const shared = {};

  if (!FREQUENCIES.has(settings.frequency)) return { shared };
  // 休日調整は繰り返しとセットの機能のため、繰り返し解除時はプロパティを出力しない
  if (settings.holidayAdjustment) shared[HOLIDAY_ADJUSTMENT_PROPERTY] = settings.holidayAdjustment;

  const parts = [`FREQ=${settings.frequency}`];
  const interval = Math.max(1, Number(settings.interval) || 1);
  if (interval > 1) parts.push(`INTERVAL=${interval}`);
  /** @type {string[]} 有効な曜日だけに絞った一覧 */
  const weekdays = (settings.weekdays ?? []).filter((day) => WEEKDAYS.some((item) => item.value === day));
  // BYDAY の序数（1SU=第1日曜、-1SU=最終日曜）は MONTHLY / YEARLY でのみ有効（RFC 5545 上 WEEKLY/DAILY では使えない）
  const weekdayOrdinal = settings.frequency === 'MONTHLY' || settings.frequency === 'YEARLY' ? Math.trunc(Number(settings.weekdayOrdinal) || 0) : 0;
  if (weekdays.length) parts.push(`BYDAY=${weekdays.map((day) => (weekdayOrdinal ? `${weekdayOrdinal}${day}` : day)).join(',')}`);
  const monthDay = monthDayToken(settings.monthDay);
  if (settings.frequency === 'MONTHLY' && monthDay) parts.push(`BYMONTHDAY=${monthDay}`);
  if (settings.frequency === 'YEARLY' && settings.month) parts.push(`BYMONTH=${Math.min(12, Math.max(1, Number(settings.month)))}`);

  const count = Math.max(0, Math.floor(Number(settings.count) || 0));
  if (count >= 1) parts.push(`COUNT=${count}`);
  else if (settings.until) {
    const until = dateToken(settings.until);
    if (until) parts.push(`UNTIL=${until}${settings.isAllDay ? '' : 'T235959Z'}`);
  }

  const recurrence = [`RRULE:${parts.join(';')}`];
  const exclusions = uniqueSortedDates(settings.exclusions);
  if (exclusions.length) {
    if (settings.isAllDay) recurrence.push(`EXDATE;VALUE=DATE:${exclusions.join(',')}`);
    else {
      const time = dayjs(settings.startDateTime).format('THHmmss');
      const zone = settings.timeZone ? `;TZID=${settings.timeZone}` : '';
      recurrence.push(`EXDATE${zone}:${exclusions.map((date) => `${date}${time}`).join(',')}`);
    }
  }
  return { recurrence, shared };
}

/** @param {string[]|undefined} recurrence @param {Record<string, string>|undefined} shared */
export function parseRecurrence(recurrence = [], shared = {}) {
  const rrule = recurrence.find((line) => line.startsWith('RRULE:'))?.slice(6) ?? '';
  const values = Object.fromEntries(
    rrule
      .split(';')
      .filter(Boolean)
      .map((part) => part.split('=')),
  );
  const exclusions = recurrence
    .filter((line) => line.startsWith('EXDATE'))
    .flatMap((line) => line.split(':').slice(1).join(':').split(','))
    .map((value) => value.replace(/\D/g, '').slice(0, 8))
    .filter((value) => value.length === 8);
  const until = values.UNTIL?.slice(0, 8) ?? '';
  // BYDAY は "MO" の素トークンと "1SU" のような序数付き（第N曜）がある。
  // 全トークンが同一の序数（または序数なし）ならフォームで表現できるため分解し、
  // 序数が混在する組み合わせは表現できないため空欄にする（保存時は元の配列が再送されて保持される）
  const bydayTokens = (values.BYDAY ?? '').split(',').filter(Boolean);
  /** @type {string[]} */
  let weekdays = [];
  /** @type {number|string} */
  let weekdayOrdinal = '';
  if (bydayTokens.length) {
    const matches = bydayTokens.map((token) => /^([+-]?\d+)?(MO|TU|WE|TH|FR|SA|SU)$/.exec(token));
    const ordinals = new Set(matches.map((match) => (match?.[1] ? Number(match[1]) : 0)));
    if (matches.every(Boolean) && ordinals.size === 1) {
      const [ordinal] = ordinals;
      weekdays = matches.map((match) => match[2]);
      weekdayOrdinal = ordinal || '';
    }
  }
  return {
    frequency: FREQUENCIES.has(values.FREQ) ? values.FREQ : '',
    interval: Number(values.INTERVAL) || 1,
    weekdays,
    weekdayOrdinal,
    monthDay: monthDayValue(values.BYMONTHDAY),
    month: Number(values.BYMONTH) || '',
    count: Number(values.COUNT) || '',
    until: until ? `${until.slice(0, 4)}-${until.slice(4, 6)}-${until.slice(6, 8)}` : '',
    exclusions: uniqueSortedDates(exclusions).map((value) => `${value.slice(0, 4)}-${value.slice(4, 6)}-${value.slice(6, 8)}`),
    holidayAdjustment: shared?.[HOLIDAY_ADJUSTMENT_PROPERTY] ?? '',
  };
}

/**
 * フォームの繰り返し設定と parseRecurrence 済みの設定が同一か判定する。
 * 未変更なら元の recurrence 配列をそのまま再送し、UI で表現できない
 * RRULE パーツ（BYDAY の序数・WKST・RDATE など）の喪失を防ぐために使う
 * @param {any} a フォーム側の設定（exclusions は文字列または配列）
 * @param {any} b parseRecurrence・テンプレート保存値などの比較対象
 * @returns {boolean} 同一なら true
 */
export function sameRecurrenceSettings(a, b) {
  if (!a || !b) return false;
  const text = (/** @type {any} */ value) => String(value ?? '').trim();
  const exclusionTokens = (/** @type {any} */ value) =>
    (Array.isArray(value) ? value : text(value).split(/[,\s]+/))
      .map((/** @type {any} */ entry) => String(entry).replace(/\D/g, '').slice(0, 8))
      .filter((/** @type {string} */ entry) => entry.length === 8)
      .sort()
      .join(',');
  const sortedWeekdays = (/** @type {any} */ value) => [...(Array.isArray(value) ? value : [])].sort().join(',');
  return (
    text(a.frequency) === text(b.frequency) &&
    (Number(a.interval) || 1) === (Number(b.interval) || 1) &&
    sortedWeekdays(a.weekdays) === sortedWeekdays(b.weekdays) &&
    text(a.weekdayOrdinal) === text(b.weekdayOrdinal) &&
    text(a.monthDay).replace(/\s/g, '') === text(b.monthDay).replace(/\s/g, '') &&
    text(a.month) === text(b.month) &&
    text(a.count) === text(b.count) &&
    text(a.until) === text(b.until) &&
    text(a.holidayAdjustment) === text(b.holidayAdjustment) &&
    exclusionTokens(a.exclusions) === exclusionTokens(b.exclusions)
  );
}

/**
 * 繰り返しイベントの "休日の扱い" (X-HANDY-HOLIDAY-ADJUSTMENT) を発生インスタンスへ適用する。
 * singleEvents で展開済みのインスタンスが休日に当たるとき、次または前の平日へ開始・終了を丸ごとずらす。
 * インスタンスはマスターの extendedProperties を引き継ぐため raw から判定できる。
 * 調整対象でない・非休日なら入力をそのまま返す
 * @param {HandyCalendarEvent} event 変換済みイベント（raw に API イベントを保持する想定）
 * @param {{holidays?: Set<string>, weekendDayIndexes?: Set<number>}} [ctx] holidays は YYYY-MM-DD キーの集合, weekendDayIndexes は休日扱いの曜日（0=日〜6=土）
 * @returns {HandyCalendarEvent}
 */
export function applyHolidayAdjustment(event, { holidays = new Set(), weekendDayIndexes = new Set([0, 6]) } = {}) {
  const mode = event?.raw?.extendedProperties?.shared?.[HOLIDAY_ADJUSTMENT_PROPERTY];
  if (mode !== 'NEXT_WEEKDAY' && mode !== 'PREVIOUS_WEEKDAY') return event;
  const isNonWorkingDay = (/** @type {Dayjs} */ date) => weekendDayIndexes.has(date.day()) || holidays.has(date.format('YYYY-MM-DD'));
  if (!isNonWorkingDay(event.startDateTime)) return event;
  const direction = mode === 'NEXT_WEEKDAY' ? 1 : -1;
  // 連続した休日（祝日＋週末など）をまとめて越える。31 日で打ち切り
  let adjusted = event.startDateTime;
  for (let i = 0; i < 31 && isNonWorkingDay(adjusted); i += 1) adjusted = adjusted.add(direction, 'day');
  if (adjusted.isSame(event.startDateTime)) return event;
  const shift = adjusted.diff(event.startDateTime, 'millisecond');
  return { ...event, startDateTime: adjusted, endDateTime: event.endDateTime.add(shift, 'millisecond') };
}
