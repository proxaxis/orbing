import { describe, expect, it, vi } from 'vitest';
import dayjs from '@/services/dayjs.js';
import { ALARM_MODES, alarmModeOfKey, alarmScheduleKey, collectAlarmEntries, isAlarmKey, normalizeAlarm, normalizeAlarms, remapStoredAlarmsEventId } from '@/services/event-alarms.js';
import { notificationChannelForKey } from '@/services/native-notifications.js';

// 保存済みアラームの読み書きをメモリで代替する
vi.mock('@/composables/useCache.js', () => {
  const storage = new Map();
  return {
    CACHE_KEYS: { ALARMS: 'orbit-alarms' },
    readCache: vi.fn(async (key, fallback) => (storage.has(key) ? storage.get(key) : fallback)),
    writeCache: vi.fn(async (key, value) => {
      storage.set(key, value);
    }),
    __storage: storage,
  };
});

describe('normalizeAlarm / normalizeAlarms', () => {
  it('有効なアラームを正規化する', () => {
    const alarm = normalizeAlarm({ id: 'a1', calendarId: 'cal-1', eventId: 'evt-1', minutes: 30, mode: 'sound-vibrate', enabled: true, createdAt: '2026-01-01T00:00:00+09:00' });
    expect(alarm).toMatchObject({ id: 'a1', calendarId: 'cal-1', eventId: 'evt-1', minutes: 30, mode: 'sound-vibrate', enabled: true });
  });

  it('必須項目が欠けたアラームは null を返す', () => {
    expect(normalizeAlarm(null)).toBeNull();
    expect(normalizeAlarm({ calendarId: 'cal-1' })).toBeNull();
    expect(normalizeAlarm({ eventId: 'evt-1' })).toBeNull();
    expect(normalizeAlarm({ calendarId: '', eventId: 'evt-1' })).toBeNull();
  });

  it('不正なモードと分数は既定値へ寄せる', () => {
    const alarm = normalizeAlarm({ calendarId: 'cal-1', eventId: 'evt-1', minutes: 'abc', mode: 'unknown' });
    expect(alarm?.mode).toBe(ALARM_MODES.SOUND_VIBRATE);
    expect(alarm?.minutes).toBe(30);
    // 分数は 0〜40320 にクランプされる
    expect(normalizeAlarm({ calendarId: 'c', eventId: 'e', minutes: -5 })?.minutes).toBe(0);
    expect(normalizeAlarm({ calendarId: 'c', eventId: 'e', minutes: 999999 })?.minutes).toBe(40320);
    // ID が無ければ生成される
    expect(alarm?.id).toBeTruthy();
  });

  it('enabled が未設定なら有効として扱う', () => {
    expect(normalizeAlarm({ calendarId: 'c', eventId: 'e' })?.enabled).toBe(true);
    expect(normalizeAlarm({ calendarId: 'c', eventId: 'e', enabled: false })?.enabled).toBe(false);
  });

  it('一覧から無効エントリを除外する', () => {
    const alarms = normalizeAlarms([{ calendarId: 'c', eventId: 'e' }, null, { calendarId: '', eventId: 'e' }, 'x']);
    expect(alarms).toHaveLength(1);
    expect(normalizeAlarms(null)).toEqual([]);
  });
});

describe('alarmScheduleKey / isAlarmKey / alarmModeOfKey', () => {
  it('モードを含むキーを生成しモードを取り出せる', () => {
    const alarm = normalizeAlarm({ id: 'a1', calendarId: 'c', eventId: 'e', mode: ALARM_MODES.VIBRATE });
    const key = alarmScheduleKey(alarm, 1700000000);
    expect(key).toBe('alarm|vibrate|a1|1700000000');
    expect(isAlarmKey(key)).toBe(true);
    expect(alarmModeOfKey(key)).toBe(ALARM_MODES.VIBRATE);
  });

  it('アラーム以外のキーはモードを取り出せない', () => {
    expect(isAlarmKey('cal-1|evt-1|1700000000|30')).toBe(false);
    expect(alarmModeOfKey('cal-1|evt-1|1700000000|30')).toBeNull();
    expect(alarmModeOfKey('alarm|bogus|a1|1')).toBeNull();
    expect(alarmModeOfKey(null)).toBeNull();
  });

  it('鳴動モードごとにネイティブの通知チャンネルが分かれる', () => {
    expect(notificationChannelForKey('alarm|sound-vibrate|a1|1')).toBe('alarm-v2-sound-vibrate');
    expect(notificationChannelForKey('alarm|sound|a1|1')).toBe('alarm-v2-sound');
    expect(notificationChannelForKey('alarm|vibrate|a1|1')).toBe('alarm-v2-vibrate');
    expect(notificationChannelForKey('cal-1|evt-1|1|30')).toBe('events');
  });
});

describe('collectAlarmEntries', () => {
  const event = {
    id: 'evt-1',
    calendarId: 'cal-1',
    summary: '朝活',
    icon: '🌅',
    startDateTime: dayjs('2026-10-20T07:00:00+09:00'),
    raw: { start: { dateTime: '2026-10-20T07:00:00+09:00' } },
  };
  const windowStart = dayjs('2026-10-19T00:00:00+09:00');
  const windowEnd = dayjs('2026-10-21T00:00:00+09:00');
  const occurrenceStarts = (evt) => [evt.startDateTime];

  it('開始 N 分前に発火するエントリを生成する', () => {
    const alarms = [normalizeAlarm({ id: 'a1', calendarId: 'cal-1', eventId: 'evt-1', minutes: 30, mode: 'sound-vibrate' })];
    const entries = collectAlarmEntries(alarms, [event], windowStart, windowEnd, occurrenceStarts);
    expect(entries).toHaveLength(1);
    const entry = entries[0];
    expect(entry.key).toMatch(/^alarm\|sound-vibrate\|a1\|/);
    expect(entry.fireAt).toBe(dayjs('2026-10-20T06:30:00+09:00').valueOf());
    expect(entry.start).toBe(dayjs('2026-10-20T07:00:00+09:00').valueOf());
    expect(entry.eid).toBe('evt-1');
    expect(entry.cid).toBe('cal-1');
    expect(entry.minutes).toBe(30);
    expect(entry.alarmId).toBe('a1');
    expect(entry.mode).toBe('sound-vibrate');
    expect(entry.title).toContain('⏰');
    expect(entry.title).toContain('朝活');
  });

  it('無効なアラーム・存在しない予定・紐づきの違う予定はエントリを作らない', () => {
    const disabled = normalizeAlarm({ id: 'a1', calendarId: 'cal-1', eventId: 'evt-1', enabled: false });
    const missing = normalizeAlarm({ id: 'a2', calendarId: 'cal-1', eventId: 'evt-gone' });
    const otherCal = normalizeAlarm({ id: 'a3', calendarId: 'cal-2', eventId: 'evt-1' });
    expect(collectAlarmEntries([disabled, missing, otherCal], [event], windowStart, windowEnd, occurrenceStarts)).toHaveLength(0);
  });

  it('繰り返しイベントは発生回ごとにエントリを作る', () => {
    const two = (evt) => [evt.startDateTime, evt.startDateTime.add(1, 'week')];
    const alarms = [normalizeAlarm({ id: 'a1', calendarId: 'cal-1', eventId: 'evt-1', minutes: 10 })];
    const entries = collectAlarmEntries(alarms, [event], windowStart, windowEnd, two);
    expect(entries).toHaveLength(2);
    // 発生回ごとに別キーになる
    expect(entries[0].key).not.toBe(entries[1].key);
    expect(entries[1].fireAt).toBe(dayjs('2026-10-27T06:50:00+09:00').valueOf());
  });
});

describe('remapStoredAlarmsEventId', () => {
  it('仮 ID に紐づくアラームをサーバ ID へ追従させる', async () => {
    const { writeCache, readCache } = await import('@/composables/useCache.js');
    await writeCache('orbit-alarms', [normalizeAlarm({ id: 'a1', calendarId: 'cal-1', eventId: 'offline-1' }), normalizeAlarm({ id: 'a2', calendarId: 'cal-1', eventId: 'evt-other' }), normalizeAlarm({ id: 'a3', calendarId: 'cal-2', eventId: 'offline-1' })]);
    expect(await remapStoredAlarmsEventId('cal-1', 'offline-1', 'evt-real')).toBe(true);
    const saved = await readCache('orbit-alarms', []);
    expect(saved.find((a) => a.id === 'a1')?.eventId).toBe('evt-real');
    expect(saved.find((a) => a.id === 'a2')?.eventId).toBe('evt-other');
    // 別カレンダーの同名 ID は対象外
    expect(saved.find((a) => a.id === 'a3')?.eventId).toBe('offline-1');
    // 移行済みなら何もしない
    expect(await remapStoredAlarmsEventId('cal-1', 'offline-1', 'evt-real')).toBe(false);
  });
});
