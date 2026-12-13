import { describe, expect, it } from 'vitest';
import { buildRecurrence, parseRecurrence, sameRecurrenceSettings, HOLIDAY_ADJUSTMENT_PROPERTY } from '@/services/rrule.js';

describe('buildRecurrence', () => {
  it('基本の RRULE を生成する', () => {
    const { recurrence, shared } = buildRecurrence({ frequency: 'WEEKLY', weekdays: ['MO', 'WE'] });
    expect(recurrence).toEqual(['RRULE:FREQ=WEEKLY;BYDAY=MO,WE']);
    expect(shared).toEqual({});
  });

  it('interval / count / until を含める', () => {
    const { recurrence } = buildRecurrence({ frequency: 'DAILY', interval: 2, until: '2026-12-31', isAllDay: true });
    expect(recurrence[0]).toBe('RRULE:FREQ=DAILY;INTERVAL=2;UNTIL=20261231');
  });

  it('終日でない場合 UNTIL に時刻を付ける', () => {
    const { recurrence } = buildRecurrence({ frequency: 'DAILY', until: '2026-12-31', isAllDay: false });
    expect(recurrence[0]).toBe('RRULE:FREQ=DAILY;UNTIL=20261231T235959Z');
  });

  it('COUNT 指定時は UNTIL を無視する', () => {
    const { recurrence } = buildRecurrence({ frequency: 'WEEKLY', count: 5, until: '2026-12-31' });
    expect(recurrence[0]).toBe('RRULE:FREQ=WEEKLY;COUNT=5');
  });

  it('不正な frequency では recurrence を返さない', () => {
    const { recurrence, shared } = buildRecurrence({ frequency: 'HOURLY' });
    expect(recurrence).toBeUndefined();
    expect(shared).toEqual({});
  });

  it('MONTHLY の BYMONTHDAY と YEARLY の BYMONTH', () => {
    expect(buildRecurrence({ frequency: 'MONTHLY', monthDay: 15 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYMONTHDAY=15');
    expect(buildRecurrence({ frequency: 'YEARLY', month: 4 }).recurrence[0]).toBe('RRULE:FREQ=YEARLY;BYMONTH=4');
  });

  it('BYMONTHDAY / BYMONTH を範囲内に丸める', () => {
    expect(buildRecurrence({ frequency: 'MONTHLY', monthDay: 99 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYMONTHDAY=31');
    expect(buildRecurrence({ frequency: 'YEARLY', month: 99 }).recurrence[0]).toBe('RRULE:FREQ=YEARLY;BYMONTH=12');
  });

  it('BYMONTHDAY の負値（月末からの指定）と複数指定を保持する', () => {
    expect(buildRecurrence({ frequency: 'MONTHLY', monthDay: -1 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYMONTHDAY=-1');
    expect(buildRecurrence({ frequency: 'MONTHLY', monthDay: '1,15' }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYMONTHDAY=1,15');
    expect(buildRecurrence({ frequency: 'MONTHLY', monthDay: '-31,-15' }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYMONTHDAY=-31,-15');
  });

  it('BYDAY の序数（第N曜・最終曜）を出力する', () => {
    expect(buildRecurrence({ frequency: 'MONTHLY', weekdays: ['SU'], weekdayOrdinal: 1 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYDAY=1SU');
    expect(buildRecurrence({ frequency: 'MONTHLY', weekdays: ['FR'], weekdayOrdinal: -1 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYDAY=-1FR');
    expect(buildRecurrence({ frequency: 'MONTHLY', weekdays: ['SU', 'MO'], weekdayOrdinal: 2 }).recurrence[0]).toBe('RRULE:FREQ=MONTHLY;BYDAY=2SU,2MO');
    // WEEKLY / DAILY では序数は RFC 上使えないため付けない
    expect(buildRecurrence({ frequency: 'WEEKLY', weekdays: ['SU'], weekdayOrdinal: 1 }).recurrence[0]).toBe('RRULE:FREQ=WEEKLY;BYDAY=SU');
  });

  it('終日の除外日を EXDATE として出力する', () => {
    const { recurrence } = buildRecurrence({ frequency: 'DAILY', isAllDay: true, exclusions: ['2026-10-10', '2026-10-05'] });
    expect(recurrence[1]).toBe('EXDATE;VALUE=DATE:20261005,20261010');
  });

  it('時間指定の除外日は開始時刻を使う', () => {
    const { recurrence } = buildRecurrence({
      frequency: 'DAILY',
      isAllDay: false,
      startDateTime: '2026-10-01T09:30:00',
      timeZone: 'Asia/Tokyo',
      exclusions: ['2026-10-10'],
    });
    expect(recurrence[1]).toBe('EXDATE;TZID=Asia/Tokyo:20261010T093000');
  });

  it('holidayAdjustment は shared プロパティへ入る', () => {
    const { shared } = buildRecurrence({ frequency: 'WEEKLY', holidayAdjustment: 'NEXT_WEEKDAY' });
    expect(shared[HOLIDAY_ADJUSTMENT_PROPERTY]).toBe('NEXT_WEEKDAY');
  });

  it('繰り返しが無い場合は holidayAdjustment を出力しない', () => {
    const { recurrence, shared } = buildRecurrence({ frequency: '', holidayAdjustment: 'NEXT_WEEKDAY' });
    expect(recurrence).toBeUndefined();
    expect(shared).toEqual({});
  });
});

describe('parseRecurrence', () => {
  it('buildRecurrence とのラウンドトリップ', () => {
    const { recurrence, shared } = buildRecurrence({
      frequency: 'WEEKLY',
      interval: 2,
      weekdays: ['TU', 'TH'],
      count: 8,
      exclusions: ['2026-10-08'],
      isAllDay: true,
      holidayAdjustment: 'PREV_WEEKDAY',
    });
    const parsed = parseRecurrence(recurrence, shared);
    expect(parsed).toMatchObject({
      frequency: 'WEEKLY',
      interval: 2,
      weekdays: ['TU', 'TH'],
      count: 8,
      exclusions: ['2026-10-08'],
      holidayAdjustment: 'PREV_WEEKDAY',
    });
  });

  it('BYMONTHDAY の負値と複数指定を保持する', () => {
    expect(parseRecurrence(['RRULE:FREQ=MONTHLY;BYMONTHDAY=-1']).monthDay).toBe(-1);
    expect(parseRecurrence(['RRULE:FREQ=MONTHLY;BYMONTHDAY=1,15']).monthDay).toBe('1,15');
  });

  it('BYDAY の序数（第N曜）を曜日と序数へ分解する', () => {
    expect(parseRecurrence(['RRULE:FREQ=MONTHLY;BYDAY=1SU'])).toMatchObject({ weekdays: ['SU'], weekdayOrdinal: 1 });
    expect(parseRecurrence(['RRULE:FREQ=MONTHLY;BYDAY=-1MO'])).toMatchObject({ weekdays: ['MO'], weekdayOrdinal: -1 });
    // 同一序数の複数曜日も表現できる
    expect(parseRecurrence(['RRULE:FREQ=MONTHLY;BYDAY=2TU,2TH'])).toMatchObject({ weekdays: ['TU', 'TH'], weekdayOrdinal: 2 });
    // 序数なしは従来どおり
    expect(parseRecurrence(['RRULE:FREQ=WEEKLY;BYDAY=MO,WE'])).toMatchObject({ weekdays: ['MO', 'WE'], weekdayOrdinal: '' });
  });

  it('序数が混在する BYDAY はフォームで表現できないため空欄にする（元の配列は再送で保持される）', () => {
    const parsed = parseRecurrence(['RRULE:FREQ=MONTHLY;BYDAY=SU,1MO']);
    expect(parsed.weekdays).toEqual([]);
    expect(parsed.weekdayOrdinal).toBe('');
    const parsed2 = parseRecurrence(['RRULE:FREQ=MONTHLY;BYDAY=1SU,-1MO']);
    expect(parsed2.weekdays).toEqual([]);
    expect(parsed2.weekdayOrdinal).toBe('');
  });

  it('UNTIL を YYYY-MM-DD に戻す', () => {
    const parsed = parseRecurrence(['RRULE:FREQ=DAILY;UNTIL=20261231T235959Z']);
    expect(parsed.until).toBe('2026-12-31');
  });

  it('recurrence なしの場合は空の設定を返す', () => {
    const parsed = parseRecurrence();
    expect(parsed.frequency).toBe('');
    expect(parsed.interval).toBe(1);
    expect(parsed.weekdays).toEqual([]);
  });
});

describe('sameRecurrenceSettings', () => {
  const parsed = parseRecurrence(['RRULE:FREQ=MONTHLY;INTERVAL=2;BYDAY=1SU;BYMONTHDAY=-1;COUNT=12;UNTIL=20261231T235959Z', 'EXDATE;VALUE=DATE:20261005', 'RDATE;VALUE=DATE:20261101']);

  it('フォーム値が初期値と同じなら true（除外日の区切り・曜日順序は正規化して比較）', () => {
    const form = {
      frequency: 'MONTHLY',
      interval: 2,
      weekdays: ['SU'],
      weekdayOrdinal: 1,
      monthDay: -1,
      month: '',
      count: 12,
      until: '2026-12-31',
      exclusions: '2026-10-05',
      holidayAdjustment: '',
    };
    expect(sameRecurrenceSettings(form, parsed)).toBe(true);
    // 序数だけ変えると false
    expect(sameRecurrenceSettings({ ...form, weekdayOrdinal: 2 }, parsed)).toBe(false);
  });

  it('除外日が区切り文字違い・順序違いでも同一なら true', () => {
    const base = parseRecurrence(['RRULE:FREQ=DAILY', 'EXDATE;VALUE=DATE:20261005,20261010']);
    const form = { frequency: 'DAILY', interval: 1, weekdays: [], monthDay: '', month: '', count: '', until: '', exclusions: '2026-10-10, 2026-10-05', holidayAdjustment: '' };
    expect(sameRecurrenceSettings(form, base)).toBe(true);
  });

  it('いずれかの項目が変わっていれば false', () => {
    const base = { frequency: 'WEEKLY', interval: 1, weekdays: ['MO'], monthDay: '', month: '', count: '', until: '', exclusions: '', holidayAdjustment: '' };
    expect(sameRecurrenceSettings({ ...base, interval: 2 }, base)).toBe(false);
    expect(sameRecurrenceSettings({ ...base, weekdays: ['TU'] }, base)).toBe(false);
    expect(sameRecurrenceSettings({ ...base, until: '2026-12-31' }, base)).toBe(false);
    expect(sameRecurrenceSettings({ ...base, holidayAdjustment: 'NEXT_WEEKDAY' }, base)).toBe(false);
    expect(sameRecurrenceSettings({ ...base, exclusions: '2026-10-05' }, base)).toBe(false);
  });

  it('比較対象が無ければ false', () => {
    expect(sameRecurrenceSettings({ frequency: 'WEEKLY' }, null)).toBe(false);
  });
});
