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

const { useCalendarStore } = await import('@/stores/calendar.js');
const { useEventStore } = await import('@/stores/event.js');
const { useEvents } = await import('@/composables/useEvents.js');
const { toTeamsEvent } = await import('@/services/teams-calendar.js');

describe('非公開イベントの表示', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
    useCalendarStore().setCalendars([{ id: 'shared@example.com', summary: '共有', accessRole: 'reader' }]);
  });

  /** @param {any} extra @returns {any} Google Calendar のイベント形 */
  const googleEvent = (id, extra = {}) => ({
    id,
    status: 'confirmed',
    updated: '2025-01-01T00:00:00Z',
    start: { dateTime: '2026-12-15T10:00:00+09:00' },
    end: { dateTime: '2026-12-15T11:00:00+09:00' },
    ...extra,
  });

  async function fetchItems(items) {
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items })));
    const eventStore = useEventStore();
    await useEvents().listEvents(2026, 11);
    await vi.waitFor(() => expect(eventStore.getCachedEntry('shared@example.com:2026:11')).toBeTruthy());
    return eventStore.getCachedEntry('shared@example.com:2026:11').items;
  }

  it('summary が伏せられた非公開イベントは "非公開" と表示する', async () => {
    const items = await fetchItems([googleEvent('p1', { visibility: 'private' }), googleEvent('n1', { summary: '定例' })]);
    expect(items.find((event) => event.id === 'p1').summary).toBe('非公開');
    expect(items.find((event) => event.id === 'n1').summary).toBe('定例');
  });

  it('summary が無くても非公開でなければ従来どおり "Unknown Event"', async () => {
    const items = await fetchItems([googleEvent('u1')]);
    expect(items.find((event) => event.id === 'u1').summary).toBe('Unknown Event');
  });

  it('主催者自身の非公開イベントは summary がそのまま見える', async () => {
    const items = await fetchItems([googleEvent('o1', { summary: '個人的な予定', visibility: 'private' })]);
    expect(items.find((event) => event.id === 'o1').summary).toBe('個人的な予定');
  });
});

describe('共有イベントのアイコン非表示', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.clearAllMocks();
    useCalendarStore().setCalendars([
      { id: 'shared@example.com', summary: '共有', accessRole: 'reader' },
      { id: 'own@example.com', summary: '自分', accessRole: 'owner' },
    ]);
  });

  /** @param {string} id @returns {any} アイコン付きの Google イベント形 */
  const iconEvent = (id) => ({
    id,
    status: 'confirmed',
    updated: '2025-01-01T00:00:00Z',
    start: { dateTime: '2026-12-15T10:00:00+09:00' },
    end: { dateTime: '2026-12-15T11:00:00+09:00' },
    extendedProperties: { shared: { icon: '🍚' } },
  });

  async function fetchItems() {
    mocks.listEventsBatch.mockImplementation(async (_token, requests) => requests.map(() => ({ ok: true, items: [iconEvent('e1')] })));
    const eventStore = useEventStore();
    await useEvents().listEvents(2026, 11);
    await vi.waitFor(() => expect(eventStore.getCachedEntry('shared@example.com:2026:11')).toBeTruthy());
    await vi.waitFor(() => expect(eventStore.getCachedEntry('own@example.com:2026:11')).toBeTruthy());
    return eventStore;
  }

  it('共有カレンダー（owner 権限なし）のイベントはアイコンを表示しない', async () => {
    const eventStore = await fetchItems();
    expect(eventStore.getCachedEntry('shared@example.com:2026:11').items.find((event) => event.id === 'e1').icon).toBeUndefined();
  });

  it('自分のカレンダーのイベントはアイコンを表示する', async () => {
    const eventStore = await fetchItems();
    expect(eventStore.getCachedEntry('own@example.com:2026:11').items.find((event) => event.id === 'e1').icon).toBe('🍚');
  });
});

describe('Teams 非公開イベントの表示', () => {
  const calendarColor = { colorId: undefined, backgroundColor: '#6264a7', foregroundColor: '#ffffff' };

  /** @param {any} extra @returns {any} Graph のイベント形 */
  const graphEvent = (extra = {}) => ({
    id: 'g1',
    isAllDay: false,
    start: { dateTime: '2026-12-15T01:00:00', timeZone: 'UTC' },
    end: { dateTime: '2026-12-15T02:00:00', timeZone: 'UTC' },
    ...extra,
  });

  it('subject が伏せられた非公開イベントは "非公開" と表示する', () => {
    const handy = toTeamsEvent(graphEvent({ sensitivity: 'private' }), 'msgraph:me/calendar', calendarColor);
    expect(handy.summary).toBe('非公開');
  });

  it('subject が無くても非公開でなければ従来どおり "Unknown Event"', () => {
    const handy = toTeamsEvent(graphEvent(), 'msgraph:me/calendar', calendarColor);
    expect(handy.summary).toBe('Unknown Event');
  });
});
