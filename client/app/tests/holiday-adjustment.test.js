import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import dayjs from '@/services/dayjs.js';
import { applyHolidayAdjustment, HOLIDAY_ADJUSTMENT_PROPERTY } from '@/services/rrule.js';

const mocks = vi.hoisted(() => ({
  listEventsBatch: vi.fn(async () => []),
}));

vi.mock('@/services/google-calendar-api.js', () => mocks);
vi.mock('@/composables/useCache.js', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    readCache: vi.fn(async (_key, fallback) => fallback),
    writeCache: vi.fn(async () => {}),
    deleteCache: vi.fn(async () => {}),
  };
});
vi.mock('@/stores/auth.js', () => ({
  useAuthStore: () => ({ token: 'token', isAuthenticated: true }),
}));
vi.mock('@/composables/useNotifications.js', () => ({ rescheduleNotifications: vi.fn(), resetNotificationHistory: vi.fn() }));
vi.mock('@/composables/useCalendarEvents.js', () => ({ resetSharedEventCache: vi.fn() }));
vi.mock('@/composables/usePeople.js', () => ({ resetSearchCache: vi.fn() }));
vi.mock('@/services/event-offline.js', () => ({
  getStoredEvents: vi.fn(async () => []),
  storedEventsForMonth: vi.fn(async () => []),
  readEventOperations: vi.fn(async () => []),
  writeEventOperations: vi.fn(async () => {}),
  removeStoredEvent: vi.fn(async () => {}),
  upsertStoredEvent: vi.fn(async () => {}),
  processEventOperations: vi.fn(async () => ({ remaining: [], synced: false })),
}));
vi.mock('@/services/event-sync-worker.js', () => ({ runEventOperation: vi.fn() }));

const { useCalendarStore } = await import('@/stores/calendar.js');
const { useEventStore } = await import('@/stores/event.js');
const { useEvents } = await import('@/composables/useEvents.js');

/** @param {string} mode @returns {any} 休日調整付き発生インスタンス相当の表示モデル */
function handyInstance(mode, start, end) {
  return {
    id: 'inst-1',
    calendarId: 'own@example.com',
    startDateTime: dayjs(start),
    endDateTime: dayjs(end),
    raw: { extendedProperties: { shared: mode ? { [HOLIDAY_ADJUSTMENT_PROPERTY]: mode } : {} } },
  };
}

describe('applyHolidayAdjustment', () => {
  it('調整プロパティが無い・不正値なら入力をそのまま返す', () => {
    const noProp = handyInstance('', '2026-01-01T10:00:00+09:00', '2026-01-01T11:00:00+09:00');
    expect(applyHolidayAdjustment(noProp)).toBe(noProp);
    const bad = handyInstance('SKIP', '2026-01-01T10:00:00+09:00', '2026-01-01T11:00:00+09:00');
    expect(applyHolidayAdjustment(bad)).toBe(bad);
  });

  it('平日ならずらさない', () => {
    // 2026-01-05 は月曜で祝日ではない
    const evt = handyInstance('NEXT_WEEKDAY', '2026-01-05T10:00:00+09:00', '2026-01-05T11:00:00+09:00');
    expect(applyHolidayAdjustment(evt)).toBe(evt);
  });

  it('土曜の発生回は NEXT_WEEKDAY で月曜へずれ、日時幅を保つ', () => {
    // 2026-01-03 は土曜
    const evt = handyInstance('NEXT_WEEKDAY', '2026-01-03T10:00:00+09:00', '2026-01-03T11:30:00+09:00');
    const adjusted = applyHolidayAdjustment(evt);
    expect(adjusted.startDateTime.format('YYYY-MM-DD HH:mm')).toBe('2026-01-05 10:00');
    expect(adjusted.endDateTime.format('YYYY-MM-DD HH:mm')).toBe('2026-01-05 11:30');
    // raw（元の発生日）は保持する
    expect(adjusted.raw).toBe(evt.raw);
  });

  it('日曜の発生回は PREVIOUS_WEEKDAY で金曜へずれる', () => {
    // 2026-01-04 は日曜
    const evt = handyInstance('PREVIOUS_WEEKDAY', '2026-01-04T09:00:00+09:00', '2026-01-04T10:00:00+09:00');
    const adjusted = applyHolidayAdjustment(evt);
    expect(adjusted.startDateTime.format('YYYY-MM-DD')).toBe('2026-01-02');
  });

  it('祝日集合に含まれる平日もずらし対象になる', () => {
    // 2026-01-02 は金曜（祝日ではないが holidays 指定で休日扱い）
    const holidays = new Set(['2026-01-02']);
    const evt = handyInstance('NEXT_WEEKDAY', '2026-01-02T10:00:00+09:00', '2026-01-02T11:00:00+09:00');
    const adjusted = applyHolidayAdjustment(evt, { holidays });
    expect(adjusted.startDateTime.format('YYYY-MM-DD')).toBe('2026-01-05');
  });

  it('連続した休日をまとめて越える（祝日+週末の連鎖）', () => {
    // 2026-05-04（月・みどりの日相当を holidays で再現）+ 5/5 祝 + 5/6 振替 → 5/7 木へ
    const holidays = new Set(['2026-05-04', '2026-05-05', '2026-05-06']);
    const evt = handyInstance('NEXT_WEEKDAY', '2026-05-04T10:00:00+09:00', '2026-05-04T11:00:00+09:00');
    const adjusted = applyHolidayAdjustment(evt, { holidays });
    expect(adjusted.startDateTime.format('YYYY-MM-DD')).toBe('2026-05-07');
  });

  it('PREVIOUS_WEEKDAY は連続した休日を逆方向に越える', () => {
    // 2026-01-04（日）の発生回で 1/2・1/1 が holidays → 2025-12-31 水へ
    const holidays = new Set(['2026-01-02', '2026-01-01']);
    const evt = handyInstance('PREVIOUS_WEEKDAY', '2026-01-04T10:00:00+09:00', '2026-01-04T11:00:00+09:00');
    const adjusted = applyHolidayAdjustment(evt, { holidays });
    expect(adjusted.startDateTime.format('YYYY-MM-DD')).toBe('2025-12-31');
  });

  it('休日曜日のカスタマイズを尊重する（日曜のみ休日なら土曜は稼働日）', () => {
    const evt = handyInstance('NEXT_WEEKDAY', '2026-01-03T10:00:00+09:00', '2026-01-03T11:00:00+09:00');
    const adjusted = applyHolidayAdjustment(evt, { weekendDayIndexes: new Set([0]) });
    expect(adjusted).toBe(evt);
    const sunday = handyInstance('NEXT_WEEKDAY', '2026-01-04T10:00:00+09:00', '2026-01-04T11:00:00+09:00');
    expect(applyHolidayAdjustment(sunday, { weekendDayIndexes: new Set([0]) }).startDateTime.format('YYYY-MM-DD')).toBe('2026-01-05');
  });
});

describe('月取得での休日調整適用', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  /** @param {any} extra 上書きフィールド @returns {any} singleEvents のインスタンス形 */
  const instance = (id, date, extra = {}) => ({
    id,
    summary: '定例',
    status: 'confirmed',
    updated: '2025-01-01T00:00:00Z',
    start: { dateTime: `${date}T10:00:00+09:00` },
    end: { dateTime: `${date}T11:00:00+09:00` },
    recurringEventId: 'master-1',
    ...extra,
  });

  it('休日調整付きインスタンスの表示日が次の平日へずれる（連休連鎖・日本の祝日）', async () => {
    const calendarStore = useCalendarStore();
    const eventStore = useEventStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    // 2026-05-04（みどりの日・月）発生分。5/5 こどもの日・5/6 振替休日を越えて 5/7 木へ
    const holidayInstance = instance('m_20260504', '2026-05-04', {
      extendedProperties: { shared: { [HOLIDAY_ADJUSTMENT_PROPERTY]: 'NEXT_WEEKDAY' } },
    });
    const normalInstance = instance('m_20260511', '2026-05-11');
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [holidayInstance, normalInstance] })));
    const events = useEvents();

    await events.listEvents(2026, 4);
    await vi.waitFor(() => expect(eventStore.getCachedEntry('own@example.com:2026:4')).toBeTruthy());

    const items = eventStore.getCachedEntry('own@example.com:2026:4').items;
    const adjusted = items.find((event) => event.id === 'm_20260504');
    const untouched = items.find((event) => event.id === 'm_20260511');
    expect(adjusted.startDateTime.format('YYYY-MM-DD')).toBe('2026-05-07');
    expect(untouched.startDateTime.format('YYYY-MM-DD')).toBe('2026-05-11');
  });

  it('PREVIOUS_WEEKDAY で前の平日へずれ、元日発生分は前年12月へ移る', async () => {
    const calendarStore = useCalendarStore();
    const eventStore = useEventStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    // 2026-01-01（元日・木）発生分を前の平日へ → 2025-12-31 水
    const newYear = instance('m_20260101', '2026-01-01', {
      extendedProperties: { shared: { [HOLIDAY_ADJUSTMENT_PROPERTY]: 'PREVIOUS_WEEKDAY' } },
    });
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [newYear] })));
    const events = useEvents();

    await events.listEvents(2026, 0);
    await vi.waitFor(() => expect(eventStore.getCachedEntry('own@example.com:2026:0')).toBeTruthy());

    const items = eventStore.getCachedEntry('own@example.com:2026:0').items;
    expect(items.find((event) => event.id === 'm_20260101').startDateTime.format('YYYY-MM-DD')).toBe('2025-12-31');
  });

  it('取得窓が 11 日前倒しになり、月境をまたぐ発生回を拾える', async () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [] })));
    const events = useEvents();

    await events.listEvents(2026, 0);
    await vi.waitFor(() => expect(mocks.listEventsBatch).toHaveBeenCalled());

    const requests = mocks.listEventsBatch.mock.calls[0][1];
    // 1 月の取得窓は 12/21〜2/1（timeMin は現在時刻を保持するため日付部分で比較）
    expect(dayjs(requests[0].query.timeMin).format('YYYY-MM-DD')).toBe('2025-12-21');
    expect(dayjs(requests[0].query.timeMax).format('YYYY-MM-DD')).toBe('2026-02-01');
  });

  it('今回取得分のカスタム休日もずらし判定に使われる', async () => {
    const calendarStore = useCalendarStore();
    const eventStore = useEventStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    // 2026-01-20（火）を覆うカスタム休日と、その日の発生インスタンス
    const customHoliday = {
      id: 'ch-1',
      summary: 'Custom Holiday',
      status: 'confirmed',
      updated: '2025-01-01T00:00:00Z',
      start: { date: '2026-01-20' },
      end: { date: '2026-01-21' },
      extendedProperties: { private: { orbitCustomHoliday: '1' } },
    };
    const onCustomHoliday = instance('m_20260120', '2026-01-20', {
      extendedProperties: { shared: { [HOLIDAY_ADJUSTMENT_PROPERTY]: 'NEXT_WEEKDAY' } },
    });
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [customHoliday, onCustomHoliday] })));
    const events = useEvents();

    await events.listEvents(2026, 0);
    await vi.waitFor(() => expect(eventStore.getCachedEntry('own@example.com:2026:0')).toBeTruthy());

    const items = eventStore.getCachedEntry('own@example.com:2026:0').items;
    expect(items.find((event) => event.id === 'm_20260120').startDateTime.format('YYYY-MM-DD')).toBe('2026-01-21');
  });
});
