/**
 * Microsoft 365 / Outlook (Teams) カレンダーの定義と Graph イベント変換。
 * BFF の microsoft グラント経由で Microsoft Graph の予定を読み取り専用で表示する
 * 仮想カレンダー。誕生日カレンダーと同じく表示・非表示のみ操作できる。
 * Vue/Pinia に依存しないためサービス層に置く。
 */
import dayjs from '@/services/dayjs.js';

/** @type {string} Teams カレンダーの仮想カレンダー ID（Google 側の ID と衝突しないアプリ固有の値） */
export const TEAMS_CALENDAR_ID = 'msgraph:me/calendar';

/**
 * Microsoft 連携が有効な場合に一覧へ注入する仮想エントリ。
 * `msgraph` フラグは Google 由来のエントリと区別するための目印で、
 * API 応答に存在しないアプリ固有のプロパティ。
 * @type {GoogleCalendarListEntry & { msgraph: true }}
 */
export const TEAMS_CALENDAR_ENTRY = Object.freeze({
  kind: 'calendar#calendarListEntry',
  id: TEAMS_CALENDAR_ID,
  summary: 'Teams',
  description: 'Microsoft 365 / Outlook カレンダー (Teams の予定) を読み取り専用で表示します。表示・非表示のみ切り替えられます。',
  backgroundColor: '#6264a7',
  foregroundColor: '#ffffff',
  accessRole: 'reader',
  msgraph: true,
});

/**
 * 指定した ID が Teams 仮想カレンダーのものか判定する
 * @param {string|null|undefined} calendarId カレンダー ID
 * @returns {boolean} Teams カレンダーの ID なら true
 */
export function isTeamsCalendarId(calendarId) {
  return calendarId === TEAMS_CALENDAR_ID;
}

/**
 * Graph の日時オブジェクトを dayjs へ変換する。
 * Prefer: outlook.timezone="UTC" で要求しているため時刻は UTC 基準で返る想定。
 * 終日イベントは日付部分だけをローカル日付として解釈する（タイムゾーンによる日付ずれ防止）
 * @param {{dateTime?: string, timeZone?: string}|undefined} value Graph の dateTimeTimeZone
 * @param {boolean} isAllDay 終日イベントか
 * @returns {dayjs.Dayjs}
 */
const toGraphDateTime = (value, isAllDay) => {
  const raw = value?.dateTime ?? '';
  return isAllDay ? dayjs(raw.slice(0, 10)) : dayjs(`${raw}Z`);
};

/**
 * Microsoft Graph のイベントを HandyCalendarEvent へ変換する
 * @param {any} evt Graph の event オブジェクト
 * @param {string} calendarId カレンダー ID
 * @param {{colorId?: string, backgroundColor?: string, foregroundColor?: string}} calendarColor カレンダーの配色
 * @returns {HandyCalendarEvent}
 */
export function toTeamsEvent(evt, calendarId, calendarColor) {
  const isAllDay = !!evt.isAllDay;
  return {
    id: evt.id ?? 'unknown',
    calendarId: calendarId ?? 'unknown',
    // 共有カレンダーの非公開イベントは subject が伏せられるため "非公開" と表示する
    summary: evt.subject ?? (evt.sensitivity === 'private' ? '非公開' : 'Unknown Event'),
    description: evt.bodyPreview ?? '',
    tags: [],
    location: evt.location?.displayName ?? '',
    startDateTime: toGraphDateTime(evt.start, isAllDay),
    endDateTime: toGraphDateTime(evt.end, isAllDay),
    isAllDay,
    icon: evt.isOnlineMeeting ? '👥' : undefined,
    eventColorId: undefined,
    calendarColorId: calendarColor.colorId,
    calendarBackgroundColor: calendarColor.backgroundColor,
    calendarForegroundColor: calendarColor.foregroundColor,
    raw: evt,
  };
}
