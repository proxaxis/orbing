<script setup>
/**
 * アラーム一覧画面。
 * 登録済みアラーム（予定の開始時刻の指定分前に音・振動で知らせる）の
 * 一覧と削除を行う。設定・追加は予定の編集画面で行う。
 */
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from '@/services/dayjs.js';
import { CACHE_KEYS, readCache } from '@/composables/useCache.js';
import { occurrenceStarts } from '@/composables/useNotifications.js';
import { useAlarms } from '@/composables/useAlarms.js';
import { ALARM_MODE_LABELS } from '@/services/event-alarms.js';
import MenuBar from '@/components/MenuBar.vue';
import IconBell from '@/components/icons/IconBell.vue';
import IconTrash from '@/components/icons/IconTrash.vue';
import IconXMark from '@/components/icons/IconXMark.vue';

const router = useRouter();
const { alarms, loadAlarms, removeAlarm } = useAlarms();

/** @type {number} 次回発生を検索する先読み日数 */
const PICKER_WINDOW_DAYS = 60;

/** @type {Ref<any[]>} 保存済みイベント一覧（アラーム対象の予定の解決用） */
const storedEvents = ref([]);

/**
 * 分数を表示用ラベルに変換する
 * @param {number} minutes 開始何分前か
 * @returns {string}
 */
function minutesLabel(minutes) {
  if (minutes === 0) return '開始時刻';
  if (minutes % 1440 === 0) return `${minutes / 1440}日前`;
  if (minutes % 60 === 0) return `${minutes / 60}時間前`;
  return `${minutes}分前`;
}

/**
 * イベントの次回発生開始を返す
 * @param {any} evt 保存済みイベント
 * @returns {Dayjs|null}
 */
function nextOccurrence(evt) {
  if (!evt) return null;
  return occurrenceStarts(evt, dayjs(), dayjs().add(PICKER_WINDOW_DAYS, 'day'))[0] ?? null;
}

/** @type {ComputedRef<Array<{alarm: any, evt: any|undefined, next: Dayjs|null, fireAt: Dayjs|null}>>} アラーム一覧の表示行 */
const alarmRows = computed(() =>
  alarms.value.map((alarm) => {
    const evt = storedEvents.value.find((e) => e.id === alarm.eventId && e.calendarId === alarm.calendarId);
    const next = evt ? nextOccurrence(evt) : null;
    return { alarm, evt, next, fireAt: next ? next.subtract(alarm.minutes, 'minute') : null };
  }),
);

/**
 * 予定の編集画面を開く（アラームの設定は編集画面で行う）
 * @param {any} evt 保存済みイベント
 * @returns {void}
 */
function openEventEditor(evt) {
  router.push({ name: 'EventEditor', query: { eid: evt.id, cid: evt.calendarId } });
}

onMounted(async () => {
  const [events] = await Promise.all([readCache(CACHE_KEYS.EVENTS, []), loadAlarms()]);
  storedEvents.value = Array.isArray(events) ? events : [];
});
</script>

<template>
  <div class="set-alarms-view">
    <MenuBar>
      <template #main>
        <h1 class="title">アラーム</h1>
      </template>
      <template #sub>
        <button class="icon-x-mark-btn" title="戻る" @click="router.back">
          <IconXMark />
        </button>
      </template>
      予定の前に音や振動で知らせるアラームの一覧
    </MenuBar>

    <section class="alarm-section">
      <p class="hint">アラームの追加や変更は予定の編集画面で行います. 予定名をタップすると編集画面を開きます.</p>

      <ul v-if="alarmRows.length" class="alarm-list">
        <li v-for="row in alarmRows" :key="row.alarm.id" class="alarm-row" :class="{ disabled: !row.alarm.enabled }">
          <div class="alarm-info">
            <button v-if="row.evt" type="button" class="alarm-title" @click="openEventEditor(row.evt)">{{ row.evt.icon ?? '' }} {{ row.evt.summary ?? row.evt.raw?.summary ?? '予定' }}</button>
            <span v-else class="alarm-title missing">予定が削除されています</span>
            <span class="alarm-meta">
              <template v-if="row.fireAt">次回 {{ row.fireAt.format('M月D日 (ddd) HH:mm') }} に鳴動 ({{ minutesLabel(row.alarm.minutes) }})</template>
              <template v-else>今後 {{ PICKER_WINDOW_DAYS }} 日以内に発生はありません</template>
            </span>
            <span class="alarm-meta"> <IconBell class="meta-icon" />{{ ALARM_MODE_LABELS[row.alarm.mode] }}<template v-if="!row.alarm.enabled"> (無効)</template> </span>
          </div>
          <button type="button" class="delete-btn" aria-label="アラームを削除" @click="removeAlarm(row.alarm.id)"><IconTrash /></button>
        </li>
      </ul>
      <p v-else class="empty-state">登録されているアラームはありません</p>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.alarm-section {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.hint {
  font-size: var(--text-size-xs);
  color: var(--text-light);
}

.alarm-list {
  display: flex;
  flex-direction: column;
}

.alarm-row {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-sm) 0;
  border-bottom: 1px solid var(--border);

  &.disabled .alarm-info {
    opacity: 0.55;
  }

  .alarm-info {
    display: flex;
    flex-direction: column;
    gap: var(--space-xxs);
    flex: 1;
    min-width: 0;
  }

  .alarm-title {
    justify-content: flex-start;
    padding: 0;
    background: transparent;
    font-size: var(--text-size-md);
    text-align: left;

    &:hover {
      color: var(--primary-light);
    }

    &.missing {
      color: var(--text-light);
    }
  }

  .alarm-meta {
    display: flex;
    align-items: center;
    gap: var(--space-xxs);
    font-size: var(--text-size-xs);
    color: var(--text-light);

    .meta-icon {
      width: 0.85em;
      height: 0.85em;
      fill: var(--text-light);
    }
  }

  .delete-btn {
    background: transparent;
    padding: var(--space-xs);

    .icons {
      fill: var(--text-light);
    }

    &:hover {
      background-color: var(--bg-2);

      .icons {
        fill: var(--danger, var(--text));
      }
    }
  }
}

.empty-state {
  font-size: var(--text-size-xs);
  color: var(--text-light);
}

.icon-x-mark-btn {
  background-color: var(--bg-1);

  &:hover {
    background-color: var(--bg-2);
  }
}
</style>
