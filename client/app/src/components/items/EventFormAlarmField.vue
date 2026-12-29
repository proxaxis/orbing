<script setup>
/**
 * EventForm のアラーム設定欄（詳細設定アコーディオン内・通知欄の下）。
 * 編集中のイベントに紐づくアラーム（開始時刻の指定分前に
 * 音・振動で知らせる）の入力行の表示と追加・削除の発行を担う。
 * 行の内容はドラフトとして編集され、フォーム送信時にイベントと一緒に保存される。
 */
import { ALARM_MODE_LABELS, ALARM_MODE_VALUES, MAX_ALARM_MINUTES } from '@/services/event-alarms.js';
import IconPlus from '@/components/icons/IconPlus.vue';
import IconXMark from '@/components/icons/IconXMark.vue';

defineProps({
  /** @type {import('vue').PropType<Array<{id: string, minutes: number, mode: string, enabled: boolean}>>} アラームの入力行（ドラフト） */
  alarms: { type: Array, required: true },
});

const emit = defineEmits(['add-alarm', 'remove-alarm']);
</script>

<template>
  <div class="alarm-rows">
    <div v-for="(alarm, index) in alarms" :key="alarm.id || `new-${index}`" class="alarm-row">
      <div class="alarm-row-main">
        <div>
          <input v-model.number="alarm.minutes" type="number" min="0" :max="MAX_ALARM_MINUTES" :aria-label="`アラーム${index + 1}のタイミング（分前）`" />
          <span>分前に</span>
        </div>
        <div>
          <select v-model="alarm.mode" :aria-label="`アラーム${index + 1}の鳴動`">
            <option v-for="mode in ALARM_MODE_VALUES" :key="mode" :value="mode">{{ ALARM_MODE_LABELS[mode] }}</option>
          </select>
          <span>で鳴らす</span>
        </div>
      </div>
      <div class="alarm-row-side">
        <label class="switch-row" title="有効/無効"><input v-model="alarm.enabled" type="checkbox" :aria-label="`アラーム${index + 1}の有効/無効`" /></label>
        <button type="button" :aria-label="`アラーム${index + 1}を削除`" @click="emit('remove-alarm', index)">
          <IconXMark />
        </button>
      </div>
    </div>
    <button type="button" class="add-button" @click="emit('add-alarm')"><IconPlus /> アラームを追加</button>
    <p class="hint">登録済みアラームの一覧は個人設定の "アラーム" から確認できます.</p>
  </div>
</template>

<style lang="scss" scoped>
.alarm-rows {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);

  input,
  select {
    background-color: var(--bg-3);
  }

  .alarm-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    border: 1px solid var(--border);
    border-radius: var(--border-radius);
    padding: var(--space-xs) var(--space-sm);

    .alarm-row-main {
      display: flex;
      align-items: center;
      gap: var(--space-xs);
      flex-grow: 1;
      flex-wrap: wrap;

      > div {
        display: flex;
        align-items: center;
        gap: var(--space-xs);

        > span {
          font-size: var(--font-size-xxs);
        }

        input[type='number'] {
          width: 5rem;
        }
      }
    }

    .alarm-row-side {
      display: flex;
      align-items: center;
      gap: var(--space-xs);
    }

    .alarm-row-side > button {
      background: var(--bg-2);

      &:hover {
        background: var(--bg-3);
      }
    }
  }

  .add-button {
    align-self: flex-start;
    width: calc(100% - 2px);
    font-size: var(--font-size-xxs);
    padding: var(--space-xs) 0;
    background-color: var(--bg-3);
    border: 1px solid var(--border);

    &:hover {
      background-color: var(--bg-4);
    }
  }

  .switch-row {
    display: flex;
    align-items: center;
  }

  .hint {
    font-size: var(--font-size-xxs);
    color: var(--text-light);
  }
}
</style>
