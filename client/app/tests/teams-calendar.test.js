import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

const mocks = vi.hoisted(() => ({
  listEventsBatch: vi.fn(async () => []),
  listCalendarView: vi.fn(async () => []),
  graphSearchEvents: vi.fn(async () => []),
  graphGetEvent: vi.fn(async () => null),
}));

vi.mock('@/services/google-calendar-api.js', () => ({ listEventsBatch: mocks.listEventsBatch }));
vi.mock('@/services/microsoft-graph-api.js', () => ({
  listCalendarView: mocks.listCalendarView,
  searchEvents: mocks.graphSearchEvents,
  getEvent: mocks.graphGetEvent,
  setTokenRefresher: vi.fn(),
}));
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
  useAuthStore: () => ({ token: 'token', msToken: 'ms-token', isAuthenticated: true }),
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

const { TEAMS_CALENDAR_ID, TEAMS_CALENDAR_ENTRY, isTeamsCalendarId, toTeamsEvent } = await import('@/services/teams-calendar.js');
const { useCalendarStore } = await import('@/stores/calendar.js');
const { useEventStore } = await import('@/stores/event.js');
const { useUserStore } = await import('@/stores/user.js');
const { useEvents } = await import('@/composables/useEvents.js');

/** @returns {any} Graph 風の時刻指定イベント */
const graphTimedEvent = (overrides = {}) => ({
  id: 'AAMkAGI2AAA=',
  subject: 'Teams 会議',
  isAllDay: false,
  isCancelled: false,
  isOnlineMeeting: true,
  bodyPreview: '議題のメモ',
  location: { displayName: 'Teams 会議' },
  start: { dateTime: '2025-11-20T03:00:00.0000000', timeZone: 'UTC' },
  end: { dateTime: '2025-11-20T03:30:00.0000000', timeZone: 'UTC' },
  ...overrides,
});

describe('isTeamsCalendarId / TEAMS_CALENDAR_ENTRY', () => {
  it('Teams カレンダー ID のみ Teams カレンダーと判定する', () => {
    expect(isTeamsCalendarId(TEAMS_CALENDAR_ID)).toBe(true);
    expect(isTeamsCalendarId('other@example.com')).toBe(false);
    expect(isTeamsCalendarId(null)).toBe(false);
  });

  it('仮想エントリは読み取り専用で msgraph フラグを持つ', () => {
    expect(TEAMS_CALENDAR_ENTRY.id).toBe(TEAMS_CALENDAR_ID);
    expect(TEAMS_CALENDAR_ENTRY.msgraph).toBe(true);
    expect(TEAMS_CALENDAR_ENTRY.accessRole).toBe('reader');
  });
});

describe('toTeamsEvent', () => {
  const color = { colorId: '1', backgroundColor: '#6264a7', foregroundColor: '#ffffff' };

  it('UTC の時刻イベントを正しい瞬間へ変換する', () => {
    const event = toTeamsEvent(graphTimedEvent(), TEAMS_CALENDAR_ID, color);

    expect(event.calendarId).toBe(TEAMS_CALENDAR_ID);
    expect(event.summary).toBe('Teams 会議');
    expect(event.isAllDay).toBe(false);
    // UTC 03:00 は JST 12:00。インスタントが正しければ unix が一致する
    expect(event.startDateTime.unix()).toBe(Date.UTC(2025, 10, 20, 3, 0, 0) / 1000);
    expect(event.endDateTime.unix()).toBe(Date.UTC(2025, 10, 20, 3, 30, 0) / 1000);
    expect(event.description).toBe('議題のメモ');
    expect(event.location).toBe('Teams 会議');
    // オンライン会議にはアイコンを付ける
    expect(event.icon).toBe('👥');
    expect(event.calendarBackgroundColor).toBe('#6264a7');
  });

  it('終日イベントは日付ずれなくローカル日付として解釈する', () => {
    const event = toTeamsEvent(graphTimedEvent({ isAllDay: true, isOnlineMeeting: false, start: { dateTime: '2025-11-22T00:00:00.0000000', timeZone: 'UTC' }, end: { dateTime: '2025-11-23T00:00:00.0000000', timeZone: 'UTC' } }), TEAMS_CALENDAR_ID, color);

    expect(event.isAllDay).toBe(true);
    expect(event.startDateTime.format('YYYY-MM-DD')).toBe('2025-11-22');
    expect(event.endDateTime.format('YYYY-MM-DD')).toBe('2025-11-23');
    expect(event.icon).toBeUndefined();
  });
});

describe('calendar store の Teams カレンダー', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  it('連携が有効なら一覧の末尾に現れ、無効なら現れない', () => {
    const calendarStore = useCalendarStore();
    const userStore = useUserStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    // 無効のときは注入しない
    expect(calendarStore.list.some((cal) => isTeamsCalendarId(cal.id))).toBe(false);

    userStore.setUseTeamsCalendar(true);
    const teams = calendarStore.list.at(-1);
    expect(teams.id).toBe(TEAMS_CALENDAR_ID);
    expect(teams.msgraph).toBe(true);
    expect(calendarStore.getCalendarName(TEAMS_CALENDAR_ID)).toBe('Teams');
  });

  it('書き込み対象カレンダーには含まれないが、表示カレンダーには含まれる', () => {
    const calendarStore = useCalendarStore();
    useUserStore().setUseTeamsCalendar(true);
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    expect(calendarStore.listWritableCalendars.some((cal) => isTeamsCalendarId(cal.id))).toBe(false);
    expect(calendarStore.listVisibleCalendars.some((cal) => isTeamsCalendarId(cal.id))).toBe(true);
  });

  it('仮想エントリは他カレンダーの更新でオフラインキャッシュへ書き戻されない', async () => {
    const { writeCache } = await import('@/composables/useCache.js');
    const calendarStore = useCalendarStore();
    useUserStore().setUseTeamsCalendar(true);
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    calendarStore.updateCalendar({ id: 'own@example.com', summary: '改名', primary: true, accessRole: 'owner' });
    const saved = writeCache.mock.calls.map((call) => call[1]).flat();
    expect(saved.some((entry) => /** @type {any} */ (entry).msgraph)).toBe(false);
  });
});

describe('Teams イベントの取得', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  it('月取得で Teams カレンダーは Graph の calendarView から取得し Google バッチには含めない', async () => {
    const calendarStore = useCalendarStore();
    const eventStore = useEventStore();
    useUserStore().setUseTeamsCalendar(true);
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [] })));
    mocks.listCalendarView.mockResolvedValue([graphTimedEvent(), graphTimedEvent({ id: 'cancelled-1', isCancelled: true })]);
    const events = useEvents();

    await events.listEvents(2025, 10);
    await vi.waitFor(() => expect(eventStore.getCachedEntry(`${TEAMS_CALENDAR_ID}:2025:10`)).toBeTruthy());

    // Google バッチには Teams カレンダー ID が渡らない
    const requests = mocks.listEventsBatch.mock.calls[0][1];
    expect(requests.some((req) => req.calendarId === TEAMS_CALENDAR_ID)).toBe(false);
    // Graph 側は期間指定で calendarView を呼ぶ
    expect(mocks.listCalendarView).toHaveBeenCalledTimes(1);
    expect(mocks.listCalendarView.mock.calls[0][1].startDateTime).toContain('2025-11-');

    // Teams の月キャッシュには変換済みイベントが Teams カレンダー ID で入り、キャンセル分は除かれる
    const items = eventStore.getCachedEntry(`${TEAMS_CALENDAR_ID}:2025:10`).items;
    expect(items.map((event) => event.id)).toEqual(['AAMkAGI2AAA=']);
    expect(items[0].calendarId).toBe(TEAMS_CALENDAR_ID);
  });

  it('イベント検索で Teams カレンダーは Graph の検索を使う', async () => {
    const calendarStore = useCalendarStore();
    useUserStore().setUseTeamsCalendar(true);
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    mocks.graphSearchEvents.mockResolvedValue([graphTimedEvent()]);
    const events = useEvents();

    const found = await events.searchEvents('会議');

    expect(mocks.graphSearchEvents).toHaveBeenCalledWith('ms-token', '会議');
    const teamsEvent = found.find((event) => event.calendarId === TEAMS_CALENDAR_ID);
    expect(teamsEvent).toBeTruthy();
    expect(teamsEvent.id).toBe('AAMkAGI2AAA=');
    // Google バッチには Teams カレンダーが混ざらない
    const requests = mocks.listEventsBatch.mock.calls[0][1];
    expect(requests.some((req) => req.calendarId === TEAMS_CALENDAR_ID)).toBe(false);
  });

  it('ID 指定の取得で Teams カレンダーは Graph の events.get を使う', async () => {
    useUserStore().setUseTeamsCalendar(true);
    useCalendarStore().setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    mocks.graphGetEvent.mockResolvedValue(graphTimedEvent());
    const events = useEvents();

    const event = await events.getEventById('AAMkAGI2AAA=', TEAMS_CALENDAR_ID);

    expect(mocks.graphGetEvent).toHaveBeenCalledWith('ms-token', 'AAMkAGI2AAA=');
    expect(event.calendarId).toBe(TEAMS_CALENDAR_ID);
    expect(event.summary).toBe('Teams 会議');
  });
});
