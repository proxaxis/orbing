<script setup>
/**
 * UserConfigView のアラーム欄。
 * アラーム管理画面 (SetAlarms) への導線と登録件数の表示を担う。
 */
import { useRouter } from 'vue-router';
import { useAlarms } from '@/composables/useAlarms.js';
import IconAngleRight from '@/components/icons/IconAngleRight.vue';
import IconAlarmClock from '@/components/icons/IconAlarmClock.vue';

const router = useRouter();
const { alarms, loadAlarms } = useAlarms();
// 登録件数の表示用に最新を読み込む（鳴動・初期化は initAlarms 済み）
void loadAlarms();
</script>

<template>
  <section class="config-section">
    <p class="hint">予定の開始時刻の前にアラームを鳴らせます. 鳴動は「音と振動」「音」「振動」から選べます.</p>
    <button type="button" class="manage-button" @click="router.push({ name: 'SetAlarms' })">
      <IconAlarmClock size="0.9rem" /><span class="manage-button-label">アラームを管理</span>
      <span v-if="alarms.length" class="manage-button-count">{{ alarms.length }} 件</span>
      <IconAngleRight />
    </button>
  </section>
</template>

<style lang="scss" scoped>
.hint {
  font-size: var(--text-size-xs);
}

.manage-button {
  align-self: stretch;
  justify-content: flex-start;
  gap: var(--space-xs);
  padding: var(--space-xs) var(--space-sm);
  border: 1px solid var(--border);
  border-radius: var(--border-radius);
  font-size: var(--text-size-sm);

  &:hover {
    background-color: var(--bg-2);
  }

  .manage-button-label {
    flex: 1;
    text-align: left;
  }

  .manage-button-count {
    font-size: var(--text-size-xs);
    color: var(--text-light);
  }
}
</style>
