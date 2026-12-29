<script setup>
import IconCalendar from '@/components/icons/IconCalendar.vue';
import IconTrash from '@/components/icons/IconTrash.vue';

/**
 * @typedef {import('@/services/event-tentative-dates.js').TentativeDateFormRow} TentativeDateFormRow
 * @typedef {Object} Props
 * @property {TentativeDateFormRow[]} candidates 候補日程の入力行
 * @property {boolean} isAllDay 終日の予定かどうか
 */
/** @type {Props} */
const props = defineProps({ candidates: { type: Array, required: true }, isAllDay: { type: Boolean, default: false } });
const emit = defineEmits(['add-candidate', 'remove-candidate', 'pick-date']);

/** @param {string} value @param {number} maxLength @returns {string} 入力から数字だけを残す */
function digitsOnly(value, maxLength = 8) {
  return String(value ?? '')
    .replace(/\D/g, '')
    .slice(0, maxLength);
}

/** @param {string} value @returns {string} 日付を桁数に応じて空白区切りで表示します。 */
function formatDateField(value) {
  if (value.length === 8) return `${value.slice(0, 4)} ${value.slice(4, 6)} ${value.slice(6, 8)}`;
  if (value.length === 6) return `${value.slice(0, 2)} ${value.slice(2, 4)} ${value.slice(4, 6)}`;
  if (value.length === 4) return `${value.slice(0, 2)} ${value.slice(2, 4)}`;
  return value;
}

/** @param {string} value @returns {string} 時刻を桁数に応じて空白区切りで表示します。 */
function formatTimeField(value) {
  if (value.length === 4) return `${value.slice(0, 2)} ${value.slice(2, 4)}`;
  return value;
}

/**
 * @param {TentativeDateFormRow} row 対象行
 * @param {string} key 更新するフィールド名
 * @param {Event} event input イベント
 * @param {number} maxLength 桁数上限
 */
function updateField(row, key, event, maxLength) {
  row[key] = digitsOnly(event.target.value, maxLength);
}
</script>

<template>
  <div class="tentative-dates-field">
    <div v-for="(row, i) in candidates" :key="i" class="candidate-row">
      <button type="button" class="date-pick-button" :aria-label="`候補${i + 1}の日付をカレンダーから選択`" @click="emit('pick-date', i)"><IconCalendar /><span>日付選択</span></button>
      <template v-if="props.isAllDay">
        <div class="candidate-date-range">
          <input :value="formatDateField(row.startDate)" inputmode="numeric" maxlength="10" placeholder="YYYY MM DD" :aria-label="`候補${i + 1}の開始日`" required data-enter-focus @input="updateField(row, 'startDate', $event, 8)" />
          <span class="candidate-sep">〜</span>
          <input :value="formatDateField(row.endDate)" inputmode="numeric" maxlength="10" placeholder="YYYY MM DD" :aria-label="`候補${i + 1}の終了日`" required data-enter-focus @input="updateField(row, 'endDate', $event, 8)" />
        </div>
      </template>
      <template v-else>
        <input :value="formatDateField(row.startDate)" class="candidate-date" inputmode="numeric" maxlength="10" placeholder="YYYY MM DD" :aria-label="`候補${i + 1}の日付`" required data-enter-focus @input="updateField(row, 'startDate', $event, 8)" />
        <div class="candidate-time-range">
          <input :value="formatTimeField(row.startTime)" inputmode="numeric" maxlength="5" placeholder="HH MM" :aria-label="`候補${i + 1}の開始時刻`" required data-enter-focus @input="updateField(row, 'startTime', $event, 4)" />
          <span class="candidate-sep">〜</span>
          <input :value="formatTimeField(row.endTime)" inputmode="numeric" maxlength="5" placeholder="HH MM" :aria-label="`候補${i + 1}の終了時刻`" required data-enter-focus @input="updateField(row, 'endTime', $event, 4)" />
        </div>
      </template>
      <button type="button" class="candidate-remove" :aria-label="`候補${i + 1}を削除`" @click="emit('remove-candidate', i)"><IconTrash /></button>
    </div>
    <button type="button" class="add-candidate" @click="emit('add-candidate')">候補を追加</button>
  </div>
</template>

<style scoped>
.tentative-dates-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.candidate-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.candidate-date,
.candidate-date-range input {
  flex: 1;
  min-width: 0;
}
.candidate-date-range {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
}
.candidate-time-range {
  display: flex;
  align-items: center;
  gap: 4px;
}
.candidate-time-range input {
  width: 70px;
}
.candidate-sep {
  color: var(--color-text-subtle);
  flex-shrink: 0;
}
.date-pick-button {
  padding: 6px;
  color: var(--color-accent);
  flex-shrink: 0;
}
.candidate-remove {
  padding: 6px;
  color: var(--color-text-subtle);
  flex-shrink: 0;
}
.add-candidate {
  align-self: flex-start;
  padding: 4px 0;
  color: var(--color-accent);
}
</style>
