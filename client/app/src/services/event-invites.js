/**
 * イベント招待（自分が参加者として呼ばれている予定）の検出ユーティリティ。
 * Google Calendar の attendees には自分を示す self フラグと回答ステータス
 * （responseStatus: needsAction / accepted / declined / tentative）があり、
 * needsAction のものを「未回答の招待」として扱う。
 * Vue/Pinia 非依存の純粋モジュール。
 */

/**
 * イベント内の自分の参加者エントリを返す
 * @param {any} evt イベント（raw に Google Calendar イベントを持つ）
 * @returns {any|null} attendees の中で self=true のエントリ。なければ null
 */
export function selfAttendeeOf(evt) {
  return evt?.raw?.attendees?.find?.((/** @type {any} */ attendee) => attendee?.self) ?? null;
}

/**
 * 自分への未回答の招待かどうか
 * @param {any} evt イベント
 * @returns {boolean}
 */
export function isPendingInvitation(evt) {
  const self = selfAttendeeOf(evt);
  return Boolean(self) && (self?.responseStatus ?? 'needsAction') === 'needsAction';
}

/**
 * 未回答の招待イベントだけを抽出する
 * @param {any[]} events イベント一覧
 * @returns {any[]}
 */
export function pendingInvitations(events) {
  return (Array.isArray(events) ? events : []).filter((evt) => isPendingInvitation(evt));
}

/**
 * 招待通知の通知済み管理用キー
 * @param {any} evt イベント
 * @returns {string}
 */
export function invitationKey(evt) {
  return `${evt?.calendarId ?? ''}|${evt?.id ?? ''}`;
}
