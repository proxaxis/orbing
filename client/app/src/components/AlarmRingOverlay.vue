<script setup>
/**
 * アラーム鳴動中の全画面オーバーレイ。
 * useAlarms の ringingAlarm がセットされている間だけ表示され、
 * 停止ボタンか予定を開く操作で鳴動を止める。
 * App.vue に常駐させる。
 */
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from '@/services/dayjs.js';
import { useAlarms } from '@/composables/useAlarms.js';
import { ALARM_MODE_LABELS } from '@/services/event-alarms.js';
import IconBell from '@/components/icons/IconBell.vue';

const router = useRouter();
const { ringingAlarm, stopAlarmRing } = useAlarms();

/** @type {ComputedRef<string>} 鳴動対象予定の開始日時テキスト */
const startText = computed(() => (ringingAlarm.value ? dayjs(ringingAlarm.value.start).format('M月D日 (ddd) HH:mm') : ''));

/** 鳴動を止めて対象予定の詳細画面を開く */
function openEvent() {
  const ringing = ringingAlarm.value;
  if (!ringing) return;
  stopAlarmRing();
  router.push({ name: 'EventDetail', query: { eid: ringing.eid, cid: ringing.cid } });
}
</script>

<template>
  <div v-if="ringingAlarm" class="alarm-ring-overlay" role="alertdialog" aria-label="アラーム">
    <div class="alarm-ring-card">
      <div class="alarm-ring-icon"><IconBell /></div>
      <p class="alarm-ring-label">アラーム ({{ ALARM_MODE_LABELS[ringingAlarm.mode] ?? '' }})</p>
      <p class="alarm-ring-summary">{{ ringingAlarm.summary || '予定' }}</p>
      <p class="alarm-ring-time">{{ startText }} 開始</p>
      <div class="alarm-ring-actions">
        <button type="button" data-app-button="secondary" @click="openEvent">予定を開く</button>
        <button type="button" data-app-button="primary" @click="stopAlarmRing">停止</button>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.alarm-ring-overlay {
  position: fixed;
  inset: 0;
  z-index: 10000;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.55);
}

.alarm-ring-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-lg) var(--space-xl);
  border-radius: var(--border-radius);
  background-color: var(--bg-1);
  color: var(--text);
  min-width: 240px;
  max-width: 90vw;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.35);
}

.alarm-ring-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 3.5rem;
  height: 3.5rem;
  border-radius: 50%;
  background-color: var(--bg-3);
  animation: alarm-ring-shake 0.9s ease-in-out infinite;

  .icons {
    width: 1.75rem;
    height: 1.75rem;
    fill: var(--primary);
  }
}

@keyframes alarm-ring-shake {
  0%,
  100% {
    transform: rotate(0deg);
  }
  20% {
    transform: rotate(12deg);
  }
  40% {
    transform: rotate(-10deg);
  }
  60% {
    transform: rotate(8deg);
  }
  80% {
    transform: rotate(-6deg);
  }
}

.alarm-ring-label {
  font-size: var(--text-size-xs);
  color: var(--text-light);
}

.alarm-ring-summary {
  font-size: var(--text-size-lg);
  font-weight: bold;
  text-align: center;
  word-break: break-word;
}

.alarm-ring-time {
  font-size: var(--text-size-sm);
  color: var(--text-light);
}

.alarm-ring-actions {
  display: flex;
  gap: var(--space-sm);
  margin-top: var(--space-xs);

  button {
    min-height: 2.5rem;
    padding: var(--space-sm) var(--space-md);
  }
}
</style>
