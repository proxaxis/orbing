import { describe, expect, it } from 'vitest';
import {
  parseTentativeDates,
  tentativeDatesOf,
  tentativeGroupOf,
  isTentativeCandidate,
  tentativeDateFromEvent,
  buildTentativeEventBody,
  confirmTentativeDateBody,
  formRowToTentativeDate,
  tentativeEventToFormRow,
  tentativeDateToFormRow,
  TENTATIVE_GROUP_PROPERTY,
  TENTATIVE_DATES_PROPERTY,
} from '@/services/event-tentative-dates.js';
import { toDayjs } from '@/services/dayjs.js';

describe('parseTentativeDates (旧形式)', () => {
  it('JSON 文字列と配列の両方を正規化して開始順に並べる', () => {
    const raw = JSON.stringify([
      { start: '2026-01-20T14:00', end: '2026-01-20T15:00' },
      { start: '2026-01-10T10:00', end: '2026-01-10T11:00' },
    ]);
    const parsed = parseTentativeDates(raw);
    expect(parsed).toEqual([
      { start: '2026-01-10T10:00', end: '2026-01-10T11:00' },
      { start: '2026-01-20T14:00', end: '2026-01-20T15:00' },
    ]);
    expect(parseTentativeDates(parsed)).toEqual(parsed);
  });

  it('不正な値 (空・解釈不能・終了<開始・形式混在) は捨てる', () => {
    const parsed = parseTentativeDates([
      null,
      {},
      { start: '', end: 'x' },
      { start: 'invalid', end: '2026-01-01T10:00' },
      { start: '2026-01-10T15:00', end: '2026-01-10T10:00' },
      { start: '2026-01-10T10:00', end: '2026-01-10T10:00' },
      { start: '2026-01-10', end: '2026-01-10T12:00' },
      { start: '2026-01-05T09:00', end: '2026-01-05T10:00' },
    ]);
    expect(parsed).toEqual([{ start: '2026-01-05T09:00', end: '2026-01-05T10:00' }]);
  });

  it('壊れた JSON や配列以外は空配列を返す', () => {
    expect(parseTentativeDates('{broken')).toEqual([]);
    expect(parseTentativeDates('42')).toEqual([]);
    expect(parseTentativeDates(null)).toEqual([]);
  });
});

describe('tentativeGroupOf / isTentativeCandidate', () => {
  it('shared 拡張プロパティのグループ ID を読み取る (raw 有無両対応)', () => {
    const raw = { extendedProperties: { shared: { [TENTATIVE_GROUP_PROPERTY]: 'group-1' } } };
    expect(tentativeGroupOf({ raw })).toBe('group-1');
    expect(tentativeGroupOf(raw)).toBe('group-1');
    expect(tentativeGroupOf({ raw: {} })).toBeNull();
    expect(tentativeGroupOf(null)).toBeNull();
  });

  it('グループ ID と status: tentative の両方が揃ったものだけ候補と判定する', () => {
    const tentative = { raw: { status: 'tentative', extendedProperties: { shared: { [TENTATIVE_GROUP_PROPERTY]: 'g' } } } };
    const main = { raw: { status: 'confirmed', extendedProperties: { shared: { [TENTATIVE_GROUP_PROPERTY]: 'g' } } } };
    const orphan = { raw: { status: 'tentative' } };
    expect(isTentativeCandidate(tentative)).toBe(true);
    expect(isTentativeCandidate(main)).toBe(false);
    expect(isTentativeCandidate(orphan)).toBe(false);
  });
});

describe('tentativeDateFromEvent', () => {
  it('HandyCalendarEvent から {start, end} を取り出す', () => {
    const evt = { isAllDay: false, startDateTime: toDayjs('2026-01-10'), endDateTime: toDayjs('2026-01-10').hour(11) };
    evt.startDateTime = evt.startDateTime.hour(10);
    expect(tentativeDateFromEvent(evt)).toEqual({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' });
  });

  it('終日イベントは排他の end をそのまま返す', () => {
    const evt = { isAllDay: true, startDateTime: toDayjs('2026-02-01'), endDateTime: toDayjs('2026-02-03') };
    expect(tentativeDateFromEvent(evt)).toEqual({ start: '2026-02-01', end: '2026-02-03' });
  });

  it('raw な Google イベントにも対応する', () => {
    const raw = { start: { dateTime: '2026-01-10T10:00:00+09:00' }, end: { dateTime: '2026-01-10T11:00:00+09:00' } };
    expect(tentativeDateFromEvent(raw)).toEqual({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' });
  });
});

describe('buildTentativeEventBody', () => {
  it('時間指定の候補イベントは tentative・通知なし・グループ ID 付きで組み立てる', () => {
    const body = buildTentativeEventBody({ summary: '面談', isAllDay: false, timeZone: 'Asia/Tokyo' }, { start: '2026-01-10T10:00', end: '2026-01-10T11:00' }, 'group-1');
    expect(body.summary).toBe('面談');
    expect(body.status).toBe('tentative');
    expect(body.start).toEqual({ dateTime: '2026-01-10T01:00:00.000Z', timeZone: 'Asia/Tokyo' });
    expect(body.end).toEqual({ dateTime: '2026-01-10T02:00:00.000Z', timeZone: 'Asia/Tokyo' });
    expect(body.reminders).toEqual({ useDefault: false, overrides: [] });
    expect(body.extendedProperties).toEqual({ shared: { [TENTATIVE_GROUP_PROPERTY]: 'group-1' } });
  });

  it('終日の候補イベントは date で組み立てる', () => {
    const body = buildTentativeEventBody({ summary: '休暇', isAllDay: true }, { start: '2026-02-01', end: '2026-02-03' }, 'g');
    expect(body.start).toEqual({ date: '2026-02-01' });
    expect(body.end).toEqual({ date: '2026-02-03' });
  });
});

describe('confirmTentativeDateBody', () => {
  it('時間指定イベントは dateTime + timeZone で確定し、グループキーを削除する', () => {
    const body = confirmTentativeDateBody({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }, { isAllDay: false, timeZone: 'Asia/Tokyo' });
    expect(body.status).toBe('confirmed');
    expect(body.start).toEqual({ dateTime: '2026-01-10T01:00:00.000Z', timeZone: 'Asia/Tokyo' });
    expect(body.end).toEqual({ dateTime: '2026-01-10T02:00:00.000Z', timeZone: 'Asia/Tokyo' });
    expect(body.extendedProperties).toEqual({ shared: { [TENTATIVE_GROUP_PROPERTY]: null, [TENTATIVE_DATES_PROPERTY]: null } });
  });

  it('終日イベントは date (排他の end) で確定する', () => {
    const body = confirmTentativeDateBody({ start: '2026-02-01', end: '2026-02-03' }, { isAllDay: true, timeZone: 'Asia/Tokyo' });
    expect(body.start).toEqual({ date: '2026-02-01' });
    expect(body.end).toEqual({ date: '2026-02-03' });
  });

  it('非主催者またはグループ未設定なら拡張プロパティを送らない', () => {
    const body = confirmTentativeDateBody({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }, { isAllDay: false, timeZone: 'Asia/Tokyo', isOrganizer: false });
    expect(body.extendedProperties).toBeUndefined();
    const noGroup = confirmTentativeDateBody({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }, { isAllDay: false, timeZone: 'Asia/Tokyo', hasGroup: false });
    expect(noGroup.extendedProperties).toBeUndefined();
  });
});

describe('formRowToTentativeDate', () => {
  it('時間指定の行をローカル日時の候補へ変換する', () => {
    expect(formRowToTentativeDate({ startDate: '20260110', startTime: '1000', endTime: '1130' }, false)).toEqual({ start: '2026-01-10T10:00', end: '2026-01-10T11:30' });
  });

  it('終了が開始以前の時間指定は終了を翌日へずらす', () => {
    expect(formRowToTentativeDate({ startDate: '20260110', startTime: '2300', endTime: '0100' }, false)).toEqual({ start: '2026-01-10T23:00', end: '2026-01-11T01:00' });
  });

  it('終日の行は end を排他日へ変換し、終了日省略は開始日と同じにする', () => {
    expect(formRowToTentativeDate({ startDate: '20260201', endDate: '20260203' }, true)).toEqual({ start: '2026-02-01', end: '2026-02-04' });
    expect(formRowToTentativeDate({ startDate: '20260201' }, true)).toEqual({ start: '2026-02-01', end: '2026-02-02' });
  });

  it('短縮形の日付入力 (6 桁/4 桁) に対応する', () => {
    expect(formRowToTentativeDate({ startDate: '260110', startTime: '1000', endTime: '1100' }, false)).toEqual({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' });
    const year = new Date().getFullYear();
    expect(formRowToTentativeDate({ startDate: '0110', startTime: '1000', endTime: '1100' }, false)).toEqual({ start: `${year}-01-10T10:00`, end: `${year}-01-10T11:00` });
  });

  it('必須項目の欠落・解釈不能なら null を返す', () => {
    expect(formRowToTentativeDate({ startDate: '' }, false)).toBeNull();
    expect(formRowToTentativeDate({ startDate: '20260110' }, false)).toBeNull();
    expect(formRowToTentativeDate({ startDate: '20260110', startTime: '1000' }, false)).toBeNull();
    expect(formRowToTentativeDate({ startDate: '123', startTime: '1000', endTime: '1100' }, false)).toBeNull();
    expect(formRowToTentativeDate(null, false)).toBeNull();
  });
});

describe('tentativeEventToFormRow / tentativeDateToFormRow', () => {
  it('候補日程イベントを時間指定の入力行へ変換する', () => {
    const evt = { id: 'evt-1', isAllDay: false, startDateTime: toDayjs('2026-01-10').hour(10), endDateTime: toDayjs('2026-01-10').hour(11).minute(30) };
    expect(tentativeEventToFormRow(evt, false)).toEqual({ eventId: 'evt-1', startDate: '20260110', startTime: '1000', endDate: '', endTime: '1130' });
    // 複製時は eventId を引き継がない
    expect(tentativeEventToFormRow(evt, false, false).eventId).toBe('');
  });

  it('終日の候補日程イベントは排他の end を含む日へ戻す', () => {
    const evt = { id: 'evt-2', isAllDay: true, startDateTime: toDayjs('2026-02-01'), endDateTime: toDayjs('2026-02-04') };
    expect(tentativeEventToFormRow(evt, true)).toEqual({ eventId: 'evt-2', startDate: '20260201', startTime: '', endDate: '20260203', endTime: '' });
  });

  it('旧形式の候補日程を入力行へ変換する', () => {
    expect(tentativeDateToFormRow({ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }, false)).toEqual({ eventId: '', startDate: '20260110', startTime: '1000', endDate: '', endTime: '1100' });
    expect(tentativeDateToFormRow({ start: '2026-02-01', end: '2026-02-04' }, true)).toEqual({ eventId: '', startDate: '20260201', startTime: '', endDate: '20260203', endTime: '' });
  });
});

describe('tentativeDatesOf (旧形式の読み取り)', () => {
  it('extendedProperties.shared の候補日程を読み取る', () => {
    const raw = { extendedProperties: { shared: { [TENTATIVE_DATES_PROPERTY]: JSON.stringify([{ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }]) } } };
    expect(tentativeDatesOf({ raw })).toEqual([{ start: '2026-01-10T10:00', end: '2026-01-10T11:00' }]);
    expect(tentativeDatesOf({ raw: {} })).toEqual([]);
    expect(tentativeDatesOf(null)).toEqual([]);
  });
});
