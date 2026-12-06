import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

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

const { BIRTHDAY_CALENDAR_ID, BIRTHDAY_CALENDAR_ENTRY, isBirthdayCalendarId, eventsQueryForCalendar, eventsFetchCalendarId } = await import('@/services/birthday-calendar.js');
const { useCalendarStore } = await import('@/stores/calendar.js');
const { useEventStore } = await import('@/stores/event.js');
const { useUserStore } = await import('@/stores/user.js');
const { useEvents } = await import('@/composables/useEvents.js');

describe('isBirthdayCalendarId / eventsQueryForCalendar', () => {
  it('誕生日カレンダー ID のみ誕生日カレンダーと判定する', () => {
    expect(isBirthdayCalendarId(BIRTHDAY_CALENDAR_ID)).toBe(true);
    expect(isBirthdayCalendarId('other@example.com')).toBe(false);
    expect(isBirthdayCalendarId(null)).toBe(false);
  });

  it('誕生日カレンダーには eventTypes=birthday を付与し、他カレンダーには付けない', () => {
    expect(eventsQueryForCalendar(BIRTHDAY_CALENDAR_ID, { timeMin: 'x' })).toEqual({ timeMin: 'x', eventTypes: ['birthday'] });
    expect(eventsQueryForCalendar('other@example.com', { timeMin: 'x' })).toEqual({ timeMin: 'x' });
  });

  it('仮想の誕生日カレンダーは primary を取得先にし、実エントリと他カレンダーは自身を使う', () => {
    // 連絡先同期の誕生日イベントは新形式アカウントでは primary カレンダー上に生成される
    expect(eventsFetchCalendarId(BIRTHDAY_CALENDAR_ENTRY)).toBe('primary');
    expect(eventsFetchCalendarId({ id: BIRTHDAY_CALENDAR_ID, summary: 'Birthdays' })).toBe(BIRTHDAY_CALENDAR_ID);
    expect(eventsFetchCalendarId(BIRTHDAY_CALENDAR_ID)).toBe(BIRTHDAY_CALENDAR_ID);
    expect(eventsFetchCalendarId('own@example.com')).toBe('own@example.com');
  });
});

describe('calendar store の誕生日カレンダー', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  it('calendarList に無くても特殊カレンダーとして一覧の末尾に現れる', () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    const birthday = calendarStore.list.at(-1);
    expect(birthday.id).toBe(BIRTHDAY_CALENDAR_ID);
    expect(birthday.birthday).toBe(true);
    expect(calendarStore.getCalendarName(BIRTHDAY_CALENDAR_ID)).toBe('特別な日');
    // カレンダー未読込（初期状態）では注入しない
    setActivePinia(createPinia());
    expect(useCalendarStore().list).toHaveLength(0);
  });

  it('Google の calendarList に実エントリがある場合は仮想エントリで重複させない', () => {
    const calendarStore = useCalendarStore();
    const realEntry = { id: BIRTHDAY_CALENDAR_ID, summary: 'Birthdays', accessRole: 'reader', backgroundColor: '#123456' };
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }, realEntry]);

    const birthdays = calendarStore.list.filter((cal) => cal.id === BIRTHDAY_CALENDAR_ID);
    expect(birthdays).toHaveLength(1);
    // Google 側の summary はアプリ内で「特別な日」に正規化される
    expect(birthdays[0].summary).toBe('特別な日');
    expect(calendarStore.getCalendarName(BIRTHDAY_CALENDAR_ID)).toBe('特別な日');
  });

  it('書き込み対象カレンダーには含まれないが、表示カレンダーには含まれる', () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    expect(calendarStore.listWritableCalendars.some((cal) => isBirthdayCalendarId(cal.id))).toBe(false);
    expect(calendarStore.listVisibleCalendars.some((cal) => isBirthdayCalendarId(cal.id))).toBe(true);
  });

  it('表示・非表示は既存の hiddenCalendarIds 経由で切り替えられる', () => {
    const calendarStore = useCalendarStore();
    const userStore = useUserStore();
    calendarStore.setCalendars([]);

    userStore.setCalendarVisibility(BIRTHDAY_CALENDAR_ID, false);
    expect(calendarStore.listVisibleCalendars.some((cal) => isBirthdayCalendarId(cal.id))).toBe(false);
    userStore.setCalendarVisibility(BIRTHDAY_CALENDAR_ID, true);
    expect(calendarStore.listVisibleCalendars.some((cal) => isBirthdayCalendarId(cal.id))).toBe(true);
  });

  it('仮想エントリは他カレンダーの更新・削除でオフラインキャッシュへ書き戻されない', async () => {
    const { writeCache } = await import('@/composables/useCache.js');
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);

    calendarStore.updateCalendar({ id: 'own@example.com', summary: '改名', primary: true, accessRole: 'owner' });
    const saved = writeCache.mock.calls.map((call) => call[1]).flat();
    expect(saved.some((entry) => /** @type {any} */ (entry).birthday)).toBe(false);
  });
});

describe('誕生日イベントの取得クエリ', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  it('イベント検索で誕生日カレンダーには eventTypes=birthday を送る', async () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    const events = useEvents();

    await events.searchEvents('誕生日');

    expect(mocks.listEventsBatch).toHaveBeenCalledTimes(1);
    const targets = mocks.listEventsBatch.mock.calls[0][1];
    // 仮想エントリは primary 上のイベントを eventTypes=birthday で取得する
    const birthdayTarget = targets.find((target) => target.query.eventTypes?.includes('birthday'));
    const normalTarget = targets.find((target) => target.calendarId === 'own@example.com');
    expect(birthdayTarget.calendarId).toBe('primary');
    expect(birthdayTarget.query.eventTypes).toEqual(['birthday']);
    expect(normalTarget.query.eventTypes).toBeUndefined();
  });

  it('実エントリの誕生日カレンダーは自身の ID を取得先にする', async () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([
      { id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' },
      { id: BIRTHDAY_CALENDAR_ID, summary: 'Birthdays', accessRole: 'reader' },
    ]);
    const events = useEvents();

    await events.searchEvents('誕生日');

    const targets = mocks.listEventsBatch.mock.calls[0][1];
    const birthdayTarget = targets.find((target) => target.query.eventTypes?.includes('birthday'));
    expect(birthdayTarget.calendarId).toBe(BIRTHDAY_CALENDAR_ID);
  });

  it('検索結果では他カレンダー上の誕生日イベントを除き、誕生日カレンダー側で拾う', async () => {
    const calendarStore = useCalendarStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    const birthdayRaw = { id: 'bday-1', summary: '誕生日', status: 'confirmed', updated: '2025-01-01T00:00:00Z', start: { date: '2025-11-22' }, end: { date: '2025-11-23' }, eventType: 'birthday' };
    const normalRaw = { id: 'evt-1', summary: '会議', status: 'confirmed', updated: '2025-01-01T00:00:00Z', start: { dateTime: '2025-11-22T10:00:00+09:00' }, end: { dateTime: '2025-11-22T11:00:00+09:00' } };
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map((req) => ({ ok: true, items: req.query.eventTypes ? [birthdayRaw] : [birthdayRaw, normalRaw] })));
    const events = useEvents();

    const found = await events.searchEvents('誕生日');

    // primary 側の結果から誕生日イベントが除かれ、誕生日カレンダー経由の 1 件だけになる
    const birthdays = found.filter((event) => event.id === 'bday-1');
    expect(birthdays).toHaveLength(1);
    expect(birthdays[0].calendarId).toBe(BIRTHDAY_CALENDAR_ID);
    expect(birthdays[0].icon).toBe('🎂');
    expect(found.some((event) => event.id === 'evt-1')).toBe(true);
  });

  it('月取得で仮想エントリは primary から誕生日イベントを取得し、他カレンダーの誕生日イベントは除く', async () => {
    const calendarStore = useCalendarStore();
    const eventStore = useEventStore();
    calendarStore.setCalendars([{ id: 'own@example.com', summary: '自分', primary: true, accessRole: 'owner' }]);
    // singleEvents=true のレスポンスは発生回ごとのインスタンス（ID サフィックス・発生日の start）になる
    const birthdayRaw = { id: 'bday-1_20251122', summary: '誕生日', status: 'confirmed', updated: '2025-01-01T00:00:00Z', start: { date: '2025-11-22' }, end: { date: '2025-11-23' }, eventType: 'birthday', recurringEventId: 'bday-1' };
    const normalRaw = { id: 'evt-1', summary: '会議', status: 'confirmed', updated: '2025-01-01T00:00:00Z', start: { dateTime: '2025-11-10T10:00:00+09:00' }, end: { dateTime: '2025-11-10T11:00:00+09:00' } };
    const cancelledRaw = { id: 'evt-2_20251115', summary: '週次定例', status: 'cancelled', updated: '2025-01-01T00:00:00Z', start: { dateTime: '2025-11-15T10:00:00+09:00' }, end: { dateTime: '2025-11-15T11:00:00+09:00' } };
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map((req) => ({ ok: true, items: req.query.eventTypes ? [birthdayRaw] : [birthdayRaw, normalRaw, cancelledRaw] })));
    const events = useEvents();

    await events.listEvents(2025, 10);
    await vi.waitFor(() => expect(eventStore.getCachedEntry(`${BIRTHDAY_CALENDAR_ID}:2025:10`)).toBeTruthy());

    const requests = mocks.listEventsBatch.mock.calls[0][1];
    const birthdayRequest = requests.find((req) => req.query.eventTypes?.includes('birthday'));
    expect(birthdayRequest.calendarId).toBe('primary');
    // 繰り返しイベントを発生回に展開するため singleEvents が必須
    expect(birthdayRequest.query.singleEvents).toBe(true);
    expect(requests.find((req) => req.calendarId === 'own@example.com').query.singleEvents).toBe(true);

    // 「特別な日」の月キャッシュには誕生日イベントが誕生日カレンダー ID で入る
    const birthdayItems = eventStore.getCachedEntry(`${BIRTHDAY_CALENDAR_ID}:2025:10`).items;
    expect(birthdayItems.map((event) => event.id)).toEqual(['bday-1_20251122']);
    expect(birthdayItems[0].calendarId).toBe(BIRTHDAY_CALENDAR_ID);
    // primary 側の月キャッシュから誕生日イベントと cancelled インスタンスは除かれる
    const primaryItems = eventStore.getCachedEntry('own@example.com:2025:10').items;
    expect(primaryItems.map((event) => event.id)).toEqual(['evt-1']);
  });
});
