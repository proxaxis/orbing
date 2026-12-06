import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import dayjs from '@/services/dayjs.js';

const readOfflineMock = vi.fn(async () => []);
const writeOfflineMock = vi.fn(async () => {});

vi.mock('@/composables/useCache.js', () => ({
  CACHE_KEYS: {
    EVENTS: 'events',
    CALENDARS: 'calendars',
    NOTIFIED_EVENTS: 'notified-events',
    NOTIFICATION_SCHEDULE: 'notification-schedule',
  },
  SYNC_TAGS: {
    NOTIFICATIONS: 'orbit-notifications',
  },
  readCache: (...args) => readOfflineMock(...args),
  writeCache: (...args) => writeOfflineMock(...args),
  registerBackgroundSync: vi.fn(async () => false),
  registerPeriodicBackgroundSync: vi.fn(async () => false),
}));

// Capacitor LocalNotifications プラグインのモック
const localNotificationsMock = {
  createChannel: vi.fn(async () => {}),
  deleteChannel: vi.fn(async () => {}),
  checkPermissions: vi.fn(async () => ({ display: 'granted' })),
  requestPermissions: vi.fn(async () => ({ display: 'granted' })),
  getPending: vi.fn(async () => ({ notifications: [] })),
  cancel: vi.fn(async () => {}),
  schedule: vi.fn(async () => {}),
  addListener: vi.fn(async () => {}),
};

vi.stubGlobal('Capacitor', {
  isNativePlatform: () => true,
  Plugins: { LocalNotifications: localNotificationsMock },
});

// モックを仕込んでから対象モジュールを読み込む
const { rescheduleNotifications, initEventNotifications } = await import('@/composables/useNotifications.js');
const { syncNativeNotifications, showNativeNotification, initNativeNotificationActions, nativeNotificationsSupported, notificationChannelForKey, nativeNotificationId } = await import('@/services/native-notifications.js');

/** @type {any} initEventNotifications が登録した通知タップハンドラ */
let actionHandler = null;

function resetMocks() {
  for (const fn of Object.values(localNotificationsMock)) fn.mockClear();
  localNotificationsMock.getPending.mockResolvedValue({ notifications: [] });
  localNotificationsMock.checkPermissions.mockResolvedValue({ display: 'granted' });
  localNotificationsMock.requestPermissions.mockResolvedValue({ display: 'granted' });
  localNotificationsMock.addListener.mockImplementation(async (name, cb) => {
    if (name === 'localNotificationActionPerformed') actionHandler = cb;
  });
  readOfflineMock.mockClear();
  writeOfflineMock.mockClear();
}

describe('ネイティブ通知の基本判定', () => {
  it('Capacitor 環境では nativeNotificationsSupported が true', () => {
    expect(nativeNotificationsSupported()).toBe(true);
  });

  it('通知キーからチャンネルを判定する', () => {
    expect(notificationChannelForKey('cal-1|evt-1|1739000000|10')).toBe('events');
    expect(notificationChannelForKey('cal-1|evt-1|1739000000|task')).toBe('tasks');
    expect(notificationChannelForKey('task-digest|2026-10-06')).toBe('tasks');
    expect(notificationChannelForKey('simple-key')).toBe('announce');
    expect(notificationChannelForKey(123)).toBe('announce');
  });

  it('通知 ID は安定した正の整数', () => {
    expect(nativeNotificationId('a|b|c|10')).toBe(nativeNotificationId('a|b|c|10'));
    expect(nativeNotificationId('a|b|c|10')).not.toBe(nativeNotificationId('a|b|c|11'));
    expect(nativeNotificationId('x')).toBeGreaterThanOrEqual(0);
    expect(nativeNotificationId('x')).toBeLessThan(2 ** 31);
  });
});

describe('syncNativeNotifications', () => {
  beforeEach(resetMocks);

  const entry = { key: 'cal-1|evt-1|1739000000|10', fireAt: 1739000000000, start: 1739000600000, eid: 'evt-1', cid: 'cal-1', summary: '朝会', icon: null, minutes: 10 };
  const format = (e, url) => ({ title: `T:${e.summary}`, options: { body: 'B', data: { url } } });

  it('エントリを OS の通知スケジューラへ登録する（初回はチャンネル作成も行う）', async () => {
    await syncNativeNotifications([entry], format);
    const channelIds = localNotificationsMock.createChannel.mock.calls.map(([channel]) => channel.id);
    expect(channelIds).toEqual(expect.arrayContaining(['events', 'tasks', 'announce']));
    // プラグインが起動時に作る Default チャンネルは削除される
    expect(localNotificationsMock.deleteChannel).toHaveBeenCalledWith({ id: 'default' });
    expect(localNotificationsMock.schedule).toHaveBeenCalledTimes(1);
    const n = localNotificationsMock.schedule.mock.calls[0][0].notifications[0];
    expect(n.id).toBe(nativeNotificationId(entry.key));
    expect(n.title).toBe('T:朝会');
    expect(n.body).toBe('B');
    expect(n.channelId).toBe('events');
    expect(n.schedule.at.getTime()).toBe(entry.fireAt);
    expect(n.schedule.allowWhileIdle).toBe(true);
    expect(n.extra.url).toBe('evt/detail?eid=evt-1&cid=cal-1');
    expect(n.extra.eid).toBe('evt-1');
    expect(n.extra.cid).toBe('cal-1');
  });

  it('不要になった登録済み通知をキャンセルし、継続分は再登録しない', async () => {
    const staleId = 999;
    localNotificationsMock.getPending.mockResolvedValue({ notifications: [{ id: staleId }, { id: nativeNotificationId(entry.key) }] });
    await syncNativeNotifications([entry], format);
    expect(localNotificationsMock.cancel).toHaveBeenCalledWith({ notifications: [{ id: staleId }] });
    expect(localNotificationsMock.schedule).not.toHaveBeenCalled();
  });
});

describe('showNativeNotification（即時配信）', () => {
  beforeEach(resetMocks);

  it('期限超過分をすぐ発火する通知として登録する', async () => {
    await showNativeNotification('タイトル', { body: '本文', tag: 'orbit-event-cal-1|evt-1|1|0', data: { eid: 'evt-1', cid: 'cal-1', url: '/evt/detail?eid=evt-1&cid=cal-1' } });
    const n = localNotificationsMock.schedule.mock.calls[0][0].notifications[0];
    expect(n.title).toBe('タイトル');
    expect(n.body).toBe('本文');
    expect(n.channelId).toBe('events');
    expect(n.schedule.at.getTime()).toBeLessThanOrEqual(Date.now() + 500);
    expect(n.extra.url).toBe('/evt/detail?eid=evt-1&cid=cal-1');
  });
});

describe('initNativeNotificationActions（タップ時遷移）', () => {
  beforeEach(resetMocks);

  it('extra.url を先頭 / 付きパスへ正規化してコールバックへ渡す', async () => {
    let actionHandler = null;
    localNotificationsMock.addListener.mockImplementation(async (name, cb) => {
      if (name === 'localNotificationActionPerformed') actionHandler = cb;
    });
    const onOpen = vi.fn();
    await initNativeNotificationActions(onOpen);
    expect(actionHandler).not.toBeNull();
    // スケジュール通知（先頭 / なし）
    actionHandler({ notification: { extra: { url: 'evt/detail?eid=a&cid=b' } } });
    expect(onOpen).toHaveBeenLastCalledWith('/evt/detail?eid=a&cid=b');
    // 即時通知（先頭 / あり → // にならないこと）
    actionHandler({ notification: { extra: { url: '/evt/detail?eid=a&cid=b' } } });
    expect(onOpen).toHaveBeenLastCalledWith('/evt/detail?eid=a&cid=b');
    // url が無い通知ではコールバックしない
    actionHandler({ notification: { extra: {} } });
    expect(onOpen).toHaveBeenCalledTimes(2);
  });
});

describe('rescheduleNotifications（ネイティブ経路の E2E）', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 9, 6, 9, 0, 0)); // 2026-10-06 09:00
    resetMocks();
    initEventNotifications();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function mockStorage(events, calendars = []) {
    readOfflineMock.mockImplementation(async (key, fallback) => {
      if (key === 'events') return events;
      if (key === 'calendars') return calendars;
      if (key === 'notified-events') return [];
      return fallback;
    });
  }

  it('未来の予定を OS スケジューラへ登録する', async () => {
    mockStorage([
      {
        id: 'evt-1',
        calendarId: 'cal-1',
        summary: '朝会',
        raw: {
          start: { dateTime: '2026-10-06T12:00:00' },
          end: { dateTime: '2026-10-06T13:00:00' },
          reminders: { useDefault: false, overrides: [{ method: 'popup', minutes: 30 }] },
        },
      },
    ]);
    await rescheduleNotifications();
    expect(localNotificationsMock.schedule).toHaveBeenCalledTimes(1);
    const n = localNotificationsMock.schedule.mock.calls[0][0].notifications[0];
    expect(n.channelId).toBe('events');
    // 12:00 開始・30分前 → 11:30 (JST)
    expect(n.schedule.at.getTime()).toBe(dayjs('2026-10-06T11:30:00').valueOf());
    expect(n.extra.url).toBe('evt/detail?eid=evt-1&cid=cal-1');
  });

  it('通知時刻を過ぎた未開始の予定は即時通知として登録する', async () => {
    mockStorage([
      {
        id: 'evt-2',
        calendarId: 'cal-1',
        summary: '朝会',
        raw: {
          start: { dateTime: '2026-10-06T10:00:00' },
          end: { dateTime: '2026-10-06T10:30:00' },
          reminders: { useDefault: false, overrides: [{ method: 'popup', minutes: 90 }] },
        },
      },
    ]);
    await rescheduleNotifications();
    expect(localNotificationsMock.schedule).toHaveBeenCalled();
    const scheduled = localNotificationsMock.schedule.mock.calls.flatMap(([arg]) => arg.notifications);
    const n = scheduled.find((item) => item.extra.eid === 'evt-2');
    expect(n).toBeDefined();
    expect(n.title).toContain('朝会');
    // 即時通知の extra.url は先頭 / 付き（タップ時に正規化される）
    expect(n.extra.url).toBe('/evt/detail?eid=evt-2&cid=cal-1');
  });

  it('起動時にタップハンドラが登録される', () => {
    // beforeEach の initEventNotifications でハンドラが登録されている
    expect(actionHandler).toBeTypeOf('function');
  });

  it('権限が未許可なら登録しない', async () => {
    localNotificationsMock.checkPermissions.mockResolvedValue({ display: 'denied' });
    mockStorage([
      {
        id: 'evt-denied',
        calendarId: 'cal-1',
        summary: '朝会',
        raw: {
          start: { dateTime: '2026-10-06T12:00:00' },
          reminders: { useDefault: false, overrides: [{ method: 'popup', minutes: 30 }] },
        },
      },
    ]);
    await rescheduleNotifications();
    expect(localNotificationsMock.schedule).not.toHaveBeenCalled();
  });
});
