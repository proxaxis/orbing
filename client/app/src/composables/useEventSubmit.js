/**
 * イベントフォームの送信ワークフローを担うコンポーザブル。
 * 作成・更新・写真アルバム紐づけ・画面遷移をここに集約する。
 */
import { useRoute, useRouter } from 'vue-router';
import { useEvents, notifyEventDataChanged } from '@/composables/useEvents.js';
import { useAlarms } from '@/composables/useAlarms.js';
import { usePhotos } from '@/composables/usePhotos.js';
import { useUserStore } from '@/stores/user.js';
import { useEventStore } from '@/stores/event.js';
import { upsertStoredEvent } from '@/services/event-offline.js';
import { remapStoredAlarmsEventId } from '@/services/event-alarms.js';
import { TAGS_SHARED_PROPERTY } from '@/services/event-tags.js';

/**
 * @typedef {Object} EventSubmitPayload
 * @property {Record<string, any>} body イベント作成/更新のリクエストボディ
 * @property {string} [calendarId] イベントを作成するカレンダー（作成時）
 * @property {GoogleCalendarAttendee[]} [attendees] フォームで指定された参加者
 * @property {boolean} [createPhotoAlbum] 写真共有アルバムを作成するか
 * @property {Array<{id: string, minutes: number, mode: string, enabled: boolean}>} [alarms] イベントに紐づくアラームの入力行（編集時）
 * @property {{group: string|null, prevGroup: string|null, rows: Array<import('@/services/event-tentative-dates.js').TentativeDateFormRow>}|null} [tentatives] 候補日程の入力行と紐づけグループ ID
 */

/**
 * イベントフォームの送信ワークフローを提供するコンポーザブル
 * @returns {Object} 送信関数群
 */
export function useEventSubmit() {
  const router = useRouter();
  const route = useRoute();
  const events = useEvents();
  const photos = usePhotos();
  const userStore = useUserStore();

  /**
   * 保存後の後処理（アルバム作成・画面遷移）
   * @param {HandyCalendarEvent|null} event 保存されたイベント
   * @param {EventSubmitPayload} payload フォームの送信内容
   * @param {Promise<HandyCalendarEvent|null>} [synced] サーバ同期の完了を追跡する Promise（アルバム作成はこの完了を待つ）
   * @returns {Promise<void>}
   */
  async function afterSubmit(event, payload, synced = null) {
    const { body, attendees = [], createPhotoAlbum = false } = payload;
    userStore.rememberEventTitle(body.summary);
    // 保存に使われたタグを候補キャッシュへ記録する
    const savedTags = body.extendedProperties?.shared?.[TAGS_SHARED_PROPERTY];
    if (savedTags) {
      try {
        userStore.rememberEventTags(JSON.parse(savedTags));
      } catch {
        // タグ履歴の記録失敗は保存処理を妨げない
      }
    }
    if (createPhotoAlbum && event) {
      // アルバム作成にはサーバ側のイベント ID が必要なため、バックグラウンド同期の
      // 完了を待ってから実行する。イベントの保存自体は完了しているため、
      // アルバム作成の失敗はエラー表示だけに留める
      void (async () => {
        try {
          const saved = (await synced) ?? event;
          if (!saved || String(saved.id).startsWith('offline-')) throw new Error('イベントのサーバ同期が完了していないためアルバムを作成できませんでした');
          const withBody = photos.applySubmitBody(saved, { ...body, attendees });
          await photos.ensureEventAlbum(withBody);
          // ensureEventAlbum は extendedProperties への PATCH と引数オブジェクトの raw 更新まで。
          // ローカル保存済みイベントには反映されないため詳細画面の紐づけ表示が出ず、
          // 続けてアップロードすると binding 未検出でアルバムを二重作成してしまう。
          // ローカルにも書き戻して一覧・詳細のキャッシュを更新する
          await upsertStoredEvent(withBody);
          useEventStore().invalidateEventCache();
          notifyEventDataChanged();
        } catch (albumError) {
          userStore.setError(true, albumError);
        }
      })();
    }
    // 更新時はイベントが返らないことがあるためクエリの指定を使い回す
    const eid = event?.id ?? route.query.eid;
    const cid = event?.calendarId ?? route.query.cid;
    router.push({ name: 'EventDetail', query: { eid, cid } });
  }

  /**
   * イベントを作成する。ローカル保存が完了したら即座に画面遷移し、
   * サーバ同期はバックグラウンド（Web Worker）に委譲する。
   * @param {EventSubmitPayload} payload フォームの送信内容
   * @returns {Promise<void>}
   */
  async function submitCreate(payload) {
    const { body, calendarId } = payload;
    userStore.setLoading(true, 'Creating event...');
    try {
      const { event, synced } = await events.createEvent(body, calendarId ?? '');
      if (!event) throw new Error('Failed to create event. No event returned.');
      // アラーム行があれば作成したイベントへ紐づける。仮 ID→サーバ ID の付け替えは
      // 同期処理 (syncCreatedEvent / キュー再送) が追従し、同期完了が先に来た
      // 場合はこちらの remap で追従する
      if (Array.isArray(payload.alarms) && payload.alarms.length) {
        await useAlarms().saveEventAlarms(event.calendarId, event.id, payload.alarms);
        void synced.then((saved) => {
          if (saved?.id && saved.id !== event.id) void remapStoredAlarmsEventId(event.calendarId, event.id, saved.id);
        });
      }
      // 候補日程は本体とは別の tentative イベントとして保存する
      if (payload.tentatives?.rows?.length) await events.syncTentativeCandidates({ calendarId: event.calendarId, summary: body.summary, isAllDay: !!body.start?.date, timeZone: body.start?.timeZone }, payload.tentatives.group, payload.tentatives.rows);
      await afterSubmit(event, payload, synced);
    } catch (err) {
      userStore.setError(true, err);
    } finally {
      userStore.setLoading(false);
    }
  }

  /**
   * 選択中のイベントを更新する
   * @param {EventSubmitPayload} payload フォームの送信内容
   * @param {HandyCalendarEvent|null} originalEvent 更新前のイベント（アルバム名の更新用）
   * @returns {Promise<void>}
   */
  async function submitUpdate(payload, originalEvent = null) {
    try {
      const { eid, cid } = route.query;
      if (typeof eid !== 'string' || typeof cid !== 'string') throw new Error('You do not have an event selected. You must select an event to update it.');
      userStore.setLoading(true, 'Updating the event...');
      await events.updateEvent(eid, cid, payload.body);
      // アラーム行がフォームから送られていればイベントの保存と同じタイミングで反映する
      if (Array.isArray(payload.alarms)) await useAlarms().saveEventAlarms(cid, eid, payload.alarms);
      // 候補日程も同様に同期する（行にない既存候補は削除される）
      if (payload.tentatives) await events.syncTentativeCandidates({ calendarId: cid, summary: payload.body.summary, isAllDay: !!payload.body.start?.date, timeZone: payload.body.start?.timeZone }, payload.tentatives.group, payload.tentatives.rows, payload.tentatives.prevGroup);
      await afterSubmit(originalEvent, payload);
    } catch (err) {
      userStore.setError(true, err);
    } finally {
      userStore.setLoading(false);
    }
  }

  /**
   * 選択中のイベントを読み込む
   * @returns {Promise<HandyCalendarEvent|null>} 読み込んだイベント
   */
  async function loadEditingEvent() {
    try {
      const { eid, cid } = route.query;
      if (typeof eid !== 'string' || typeof cid !== 'string') throw new Error('You do not have an event selected. You must select an event to edit it.');
      userStore.setLoading(true, 'Loading the event...');
      const result = await events.getEventById(eid, cid);
      if (!result) throw new Error('The event could not be found. Go back to the calendar and select a different event.');
      return result;
    } catch (err) {
      userStore.setError(true, err);
      return null;
    } finally {
      userStore.setLoading(false);
    }
  }

  return { submitCreate, submitUpdate, loadEditingEvent };
}
