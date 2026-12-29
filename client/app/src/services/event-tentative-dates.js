/**
 * 予定に紐づく候補日程 (仮日程) のモデルを担う純粋モジュール。
 * 候補は本体とは別の status: 'tentative' イベントとして作成し、
 * 本体と候補の双方に shared 拡張プロパティ orbitTentativeGroup (UUID) を持たせて紐づける。
 * 「確定」で本体の start/end をその候補へ書き換え、残りの候補イベントは削除する。
 * Vue / Pinia に依存しないため Service Worker からも参照できる。
 */
import dayjs from '@/services/dayjs.js';

/** @type {string} 本体と候補日程を紐づけるグループ ID を保持する shared 拡張プロパティのキー */
export const TENTATIVE_GROUP_PROPERTY = 'orbitTentativeGroup';

/** @type {string} 旧形式 (候補を JSON で本体へ保持していた) の shared 拡張プロパティキー。掃除と移行用に残す */
export const TENTATIVE_DATES_PROPERTY = 'orbitTentativeDates';

/**
 * @typedef {Object} TentativeDate
 * @property {string} start 候補の開始。終日は 'YYYY-MM-DD'、時間指定はローカル日時 'YYYY-MM-DDTHH:mm'
 * @property {string} end 候補の終了。終日は排他 (終了日の翌日)、時間指定は同形式
 */

/**
 * イベントに設定された候補日程グループ ID を返す
 * @param {any} evt イベント (HandyCalendarEvent または raw な GoogleCalendarEvent)
 * @returns {string|null}
 */
export function tentativeGroupOf(evt) {
  const raw = evt?.raw ?? evt;
  const group = raw?.extendedProperties?.shared?.[TENTATIVE_GROUP_PROPERTY];
  return typeof group === 'string' && group ? group : null;
}

/**
 * 候補日程として作成された tentative イベントかどうか
 * @param {any} evt イベント (HandyCalendarEvent または raw な GoogleCalendarEvent)
 * @returns {boolean}
 */
export function isTentativeCandidate(evt) {
  const raw = evt?.raw ?? evt;
  return Boolean(tentativeGroupOf(evt)) && raw?.status === 'tentative';
}

/**
 * 候補日程イベントから確定用の {start, end} を取り出す
 * @param {any} evt 候補日程イベント (HandyCalendarEvent または raw な GoogleCalendarEvent)
 * @returns {TentativeDate|null}
 */
export function tentativeDateFromEvent(evt) {
  const isDate = evt?.isAllDay ?? !evt?.start?.dateTime;
  const s = evt?.startDateTime ?? dayjs(evt?.start?.dateTime ?? evt?.start?.date);
  const e = evt?.endDateTime ?? dayjs(evt?.end?.dateTime ?? evt?.end?.date);
  if (!s?.isValid?.() || !e?.isValid?.()) return null;
  return isDate ? { start: s.format('YYYY-MM-DD'), end: e.format('YYYY-MM-DD') } : { start: s.format('YYYY-MM-DDTHH:mm'), end: e.format('YYYY-MM-DDTHH:mm') };
}

/**
 * 候補日程イベントを作成・更新するためのイベントボディを組み立てる。
 * 通知は全て無効化し、status: tentative とグループ ID を付与する
 * @param {{summary?: string, isAllDay: boolean, timeZone?: string}} mainEvent 本体イベント情報
 * @param {TentativeDate} candidate 候補の日時
 * @param {string} group 紐づけグループ ID
 * @returns {Object} イベント作成・更新用ボディ
 */
export function buildTentativeEventBody({ summary, isAllDay, timeZone }, candidate, group) {
  return {
    summary: summary ?? '',
    status: 'tentative',
    start: isAllDay ? { date: candidate.start } : { dateTime: dayjs(candidate.start).toISOString(), timeZone },
    end: isAllDay ? { date: candidate.end } : { dateTime: dayjs(candidate.end).toISOString(), timeZone },
    reminders: { useDefault: false, overrides: [] },
    extendedProperties: { shared: { [TENTATIVE_GROUP_PROPERTY]: group } },
  };
}

/**
 * 候補を確定したときに本体イベントへ適用する更新ペイロードを組み立てる。
 * 本体の start/end を候補へ書き換えて確定状態に戻し、グループキーを削除する
 * @param {TentativeDate} candidate 確定する候補
 * @param {{isAllDay: boolean, timeZone: string, isOrganizer?: boolean, hasGroup?: boolean}} options イベントの終日設定とタイムゾーン
 * @returns {Object}
 */
export function confirmTentativeDateBody(candidate, { isAllDay, timeZone, isOrganizer = true, hasGroup = true }) {
  const body = {
    status: 'confirmed',
    start: isAllDay ? { date: candidate.start } : { dateTime: dayjs(candidate.start).toISOString(), timeZone },
    end: isAllDay ? { date: candidate.end } : { dateTime: dayjs(candidate.end).toISOString(), timeZone },
  };
  if (isOrganizer && hasGroup) body.extendedProperties = { shared: { [TENTATIVE_GROUP_PROPERTY]: null, [TENTATIVE_DATES_PROPERTY]: null } };
  return body;
}

/**
 * 候補 1 件を正規化する。日付が解釈できない・終了が開始より前なら null を返す。
 * @param {any} candidate 保存データ
 * @returns {TentativeDate|null}
 */
function normalizeTentativeDate(candidate) {
  if (!candidate || typeof candidate !== 'object') return null;
  const start = String(candidate.start ?? '');
  const end = String(candidate.end ?? '');
  if (!start || !end) return null;
  const s = dayjs(start);
  const e = dayjs(end);
  if (!s.isValid() || !e.isValid() || e.isBefore(s) || s.isSame(e)) return null;
  // 同じ形式 (日付のみ / 日時) で揃っていないものは捨てる
  const startIsDate = !start.includes('T');
  const endIsDate = !end.includes('T');
  if (startIsDate !== endIsDate) return null;
  return {
    start: startIsDate ? s.format('YYYY-MM-DD') : s.format('YYYY-MM-DDTHH:mm'),
    end: endIsDate ? e.format('YYYY-MM-DD') : e.format('YYYY-MM-DDTHH:mm'),
  };
}

/**
 * 候補日程の一覧を正規化する。JSON 文字列・配列どちらも受け付け、
 * 開始が早い順に並べて返す。
 * @param {any} value 保存値 (JSON 文字列または配列)
 * @returns {TentativeDate[]}
 */
export function parseTentativeDates(value) {
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      return [];
    }
  }
  if (!Array.isArray(list)) return [];
  return list
    .map(normalizeTentativeDate)
    .filter(Boolean)
    .sort((a, b) => (a.start < b.start ? -1 : a.start > b.start ? 1 : 0));
}

/**
 * 旧形式でイベントに紐づけられていた候補日程を返す (tentative イベントへの移行用)
 * @param {any} evt イベント (HandyCalendarEvent または raw な GoogleCalendarEvent)
 * @returns {TentativeDate[]}
 */
export function tentativeDatesOf(evt) {
  const raw = evt?.raw ?? evt;
  return parseTentativeDates(raw?.extendedProperties?.shared?.[TENTATIVE_DATES_PROPERTY]);
}

/**
 * @typedef {Object} TentativeDateFormRow フォームの候補日程入力行 (桁のみの日時文字列)
 * @property {string} [eventId] 既存の候補日程イベント ID (新規行は空)
 * @property {string} startDate 開始日 (YYYYMMDD。6/4 桁の短縮形も可)
 * @property {string} startTime 開始時刻 (HHmm または HH。時間指定のみ)
 * @property {string} endDate 終了日 (YYYYMMDD。終日候補のみ、含む日)
 * @property {string} endTime 終了時刻 (HHmm または HH。時間指定のみ)
 */

/**
 * 桁のみの日付入力を 'YYYY-MM-DD' へ変換する。既存フォームと同じ
 * 8/6/4 桁の短縮形に対応する。解釈できない場合は null を返す
 * @param {any} digits 入力値
 * @returns {string|null}
 */
function digitsToDate(digits) {
  const d = String(digits ?? '').replace(/\D/g, '');
  let year = dayjs().year(),
    month,
    day;
  if (d.length === 8) {
    year = Number(d.slice(0, 4));
    month = Number(d.slice(4, 6));
    day = Number(d.slice(6, 8));
  } else if (d.length === 6) {
    year = 2000 + Number(d.slice(0, 2));
    month = Number(d.slice(2, 4));
    day = Number(d.slice(4, 6));
  } else if (d.length === 4) {
    month = Number(d.slice(0, 2));
    day = Number(d.slice(2, 4));
  } else {
    return null;
  }
  if (!month || month > 12 || !day || day > 31) return null;
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

/**
 * 桁のみの時刻入力を 'HH:mm' へ変換する。HHmm / HH の形式に対応する。
 * 解釈できない場合は null を返す
 * @param {any} digits 入力値
 * @returns {string|null}
 */
function digitsToTime(digits) {
  const d = String(digits ?? '').replace(/\D/g, '');
  if (d.length === 4) return `${d.slice(0, 2)}:${d.slice(2, 4)}`;
  if (d.length === 2) return `${d.slice(0, 2)}:00`;
  return null;
}

/**
 * フォームの入力行を保存用の候補日程へ変換する。必須項目が欠けていれば null。
 * 時間指定で終了が開始以前なら翌日扱いにする
 * @param {TentativeDateFormRow} row 入力行
 * @param {boolean} isAllDay 終日イベントかどうか
 * @returns {TentativeDate|null}
 */
export function formRowToTentativeDate(row, isAllDay) {
  const start = digitsToDate(row?.startDate);
  if (!start) return null;
  if (isAllDay) {
    const end = digitsToDate(row?.endDate) ?? start;
    return { start, end: dayjs(end).add(1, 'day').format('YYYY-MM-DD') };
  }
  const startTime = digitsToTime(row?.startTime);
  const endTime = digitsToTime(row?.endTime);
  if (!startTime || !endTime) return null;
  // "23:00〜01:00" のような日跨ぎは終了を翌日へずらす
  if (`${start}T${endTime}` <= `${start}T${startTime}`) return { start: `${start}T${startTime}`, end: `${dayjs(start).add(1, 'day').format('YYYY-MM-DD')}T${endTime}` };
  return { start: `${start}T${startTime}`, end: `${start}T${endTime}` };
}

/**
 * 候補日程をフォームの入力行へ変換する (旧形式の移行用。eventId は付かない)
 * @param {TentativeDate} candidate 候補日程
 * @param {boolean} isAllDay 終日イベントかどうか
 * @returns {TentativeDateFormRow}
 */
export function tentativeDateToFormRow(candidate, isAllDay) {
  if (isAllDay) {
    return { eventId: '', startDate: String(candidate.start).replaceAll('-', ''), startTime: '', endDate: dayjs(candidate.end).subtract(1, 'day').format('YYYYMMDD'), endTime: '' };
  }
  return { eventId: '', startDate: String(candidate.start).slice(0, 10).replaceAll('-', ''), startTime: String(candidate.start).slice(11, 16).replace(':', ''), endDate: '', endTime: String(candidate.end).slice(11, 16).replace(':', '') };
}

/**
 * 候補日程イベントをフォームの入力行へ変換する
 * @param {any} evt 候補日程イベント (HandyCalendarEvent)
 * @param {boolean} isAllDay 終日イベントかどうか
 * @param {boolean} [keepId=true] 既存候補として eventId を保持するか (複製時は false)
 * @returns {TentativeDateFormRow}
 */
export function tentativeEventToFormRow(evt, isAllDay, keepId = true) {
  const eventId = keepId ? (evt?.id ?? '') : '';
  if (isAllDay) {
    return { eventId, startDate: evt.startDateTime.format('YYYYMMDD'), startTime: '', endDate: evt.endDateTime.subtract(1, 'day').format('YYYYMMDD'), endTime: '' };
  }
  return { eventId, startDate: evt.startDateTime.format('YYYYMMDD'), startTime: evt.startDateTime.format('HHmm'), endDate: '', endTime: evt.endDateTime.format('HHmm') };
}
