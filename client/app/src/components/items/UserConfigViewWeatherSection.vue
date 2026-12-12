<script setup>
/**
 * UserConfigView の天気欄。
 * カレンダーの日付セルに表示する向こう 1 週間分の天気の場所を設定する。
 * 場所名は Open-Meteo のジオコーディングで座標へ解決される。
 */
import { ref, watch } from 'vue';
import { useUserStore } from '@/stores/user.js';
import { useWeather } from '@/composables/useWeather.js';

const userStore = useUserStore();
const weather = useWeather();

/** @type {import('vue').Ref<string>} 入力中の場所名（保存はデバウンス） */
const locationInput = ref(userStore.weatherLocation);
/** @type {ReturnType<typeof setTimeout>|null} */
let saveTimer = null;

watch(locationInput, (value) => {
  if (saveTimer) clearTimeout(saveTimer);
  saveTimer = setTimeout(() => userStore.setWeatherLocation(value), 500);
});
// 他デバイスの設定同期などで外部から値が変わった場合に追随する
watch(
  () => userStore.weatherLocation,
  (value) => {
    if (value !== locationInput.value) locationInput.value = value;
  },
);
</script>

<template>
  <section class="config-section">
    <p class="hint">場所を設定すると、カレンダーの日付セルに向こう 1 週間分の天気が表示されます.</p>
    <div class="weather-location-row">
      <input v-model="locationInput" type="text" placeholder="例: 東京都港区" aria-label="天気の場所" />
    </div>
    <p v-if="weather.resolvedLabel" class="hint">解決済み: {{ weather.resolvedLabel }}</p>
    <p v-if="weather.resolveError" class="hint weather-error">{{ weather.resolveError }}</p>
    <p class="hint">天気情報は Open-Meteo から取得します. 表示はアプリ起動時と日付が変わったときに更新されます.</p>
  </section>
</template>

<style lang="scss" scoped>
.hint {
  font-size: var(--text-size-xs);
}

.weather-location-row {
  display: flex;
  gap: var(--space-xs);

  input {
    flex: 1 1 auto;
    min-width: 0;
    padding: var(--space-xs) var(--space-sm);
    border: 1px solid var(--border);
    border-radius: var(--border-radius);
    background: var(--bg-1);
    color: var(--text);
  }
}

.weather-error {
  color: var(--danger);
}
</style>
