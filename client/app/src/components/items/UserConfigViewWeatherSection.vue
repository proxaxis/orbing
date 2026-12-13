<script setup>
/**
 * UserConfigView の天気欄。
 * カレンダーの日付セルに表示する向こう 1 週間分の天気の場所を設定する。
 * 場所名は Open-Meteo のジオコーディングで座標へ解決される。
 * 入力に対する地名サジェストと、端末の位置情報からの現在地設定が使える。
 */
import { ref, watch } from 'vue';
import { useUserStore } from '@/stores/user.js';
import { useWeather } from '@/composables/useWeather.js';
import { suggestLocations } from '@/services/weather.js';
import IconLocationDot from '@/components/icons/IconLocationDot.vue';

const userStore = useUserStore();
const weather = useWeather();

/** @type {import('vue').Ref<string>} 入力中の場所名（保存はデバウンス） */
const locationInput = ref(userStore.weatherLocation);
/** @type {import('vue').Ref<import('@/services/weather.js').GeoLocation[]>} 地名サジェスト候補 */
const suggestions = ref([]);
/** @type {import('vue').Ref<boolean>} 現在地の取得中フラグ */
const geoBusy = ref(false);
/** @type {import('vue').Ref<string>} 現在地取得のエラーメッセージ */
const geoError = ref('');
/** @type {ReturnType<typeof setTimeout>|null} */
let saveTimer = null;
/** @type {ReturnType<typeof setTimeout>|null} */
let suggestTimer = null;
/** サジェスト取得の世代番号（遅延レスポンスの上書き防止） */
let suggestSeq = 0;
/** サジェスト選択・現在地設定によるプログラム的な入力変更を区別するフラグ */
let inputPicked = false;

watch(locationInput, (value) => {
  if (saveTimer) clearTimeout(saveTimer);
  if (suggestTimer) clearTimeout(suggestTimer);
  if (inputPicked) {
    // サジェスト選択や現在地設定による変更。保存は選択時に座標付きで済んでいる
    inputPicked = false;
    suggestions.value = [];
    return;
  }
  saveTimer = setTimeout(() => userStore.setWeatherLocation(value), 500);
  const query = value.trim();
  if (query.length < 2) {
    suggestions.value = [];
    return;
  }
  suggestTimer = setTimeout(async () => {
    const seq = ++suggestSeq;
    const list = await suggestLocations(query);
    if (seq === suggestSeq) suggestions.value = list;
  }, 300);
});
// 他デバイスの設定同期などで外部から値が変わった場合に追随する
watch(
  () => userStore.weatherLocation,
  (value) => {
    if (value !== locationInput.value) locationInput.value = value;
  },
);

/**
 * サジェスト候補を選択して座標付きで保存する
 * @param {import('@/services/weather.js').GeoLocation} item 候補
 */
function pickSuggestion(item) {
  inputPicked = true;
  suggestions.value = [];
  locationInput.value = item.label;
  userStore.setWeatherLocation(item.label, { latitude: item.latitude, longitude: item.longitude });
}

/**
 * 端末の位置情報を取得して天気の場所へ設定する
 * @returns {Promise<void>}
 */
async function useCurrentLocation() {
  geoError.value = '';
  if (!navigator.geolocation) {
    geoError.value = 'この端末では現在地を取得できません';
    return;
  }
  geoBusy.value = true;
  try {
    const position = await new Promise((resolve, reject) => navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 10_000 }));
    inputPicked = true;
    suggestions.value = [];
    locationInput.value = '現在地';
    userStore.setWeatherLocation('現在地', { latitude: position.coords.latitude, longitude: position.coords.longitude });
  } catch {
    geoError.value = '現在地を取得できませんでした. 端末の位置情報設定を確認してください';
  } finally {
    geoBusy.value = false;
  }
}
</script>

<template>
  <section class="config-section">
    <p class="hint">場所を設定すると、カレンダーの日付セルに向こう 1 週間分の天気が表示されます.</p>
    <div class="weather-location-row">
      <input v-model="locationInput" type="text" placeholder="例: 東京都港区" aria-label="天気の場所" />
      <button type="button" class="clear-cache-button" :disabled="geoBusy" @click="useCurrentLocation"><IconLocationDot />{{ geoBusy ? '取得中...' : '現在地' }}</button>
    </div>
    <ul v-if="suggestions.length" class="weather-suggestions">
      <li v-for="item in suggestions" :key="`${item.latitude},${item.longitude}`">
        <button type="button" @click="pickSuggestion(item)">{{ item.label }}</button>
      </li>
    </ul>
    <p v-if="weather.resolvedLabel" class="hint">解決済み: {{ weather.resolvedLabel }}</p>
    <p v-if="weather.resolveError" class="hint weather-error">{{ weather.resolveError }}</p>
    <p v-if="geoError" class="hint weather-error">{{ geoError }}</p>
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
  align-items: center;

  input {
    flex: 1 1 auto;
    min-width: 0;
    padding: var(--space-xs) var(--space-sm);
    border: 1px solid var(--border);
    border-radius: var(--border-radius);
    background: var(--bg-1);
    color: var(--text);
  }

  .clear-cache-button {
    flex: 0 0 auto;
    gap: var(--space-xs);
    padding: var(--space-xs) var(--space-sm);
    border: 1px solid var(--border);
    border-radius: var(--border-radius);
    white-space: nowrap;

    &:hover:not(:disabled) {
      background-color: var(--bg-2);
    }

    &:disabled {
      opacity: 0.6;
    }
  }
}

.weather-suggestions {
  margin: 0;
  padding: 0;
  list-style: none;
  border: 1px solid var(--border);
  border-radius: var(--border-radius);
  background: var(--bg-1);
  overflow: hidden;

  li + li {
    border-top: 1px solid var(--border);
  }

  button {
    display: block;
    width: 100%;
    padding: var(--space-xs) var(--space-sm);
    border: none;
    background: none;
    color: var(--text);
    text-align: left;
    cursor: pointer;

    &:hover {
      background-color: var(--bg-2);
    }
  }
}

.weather-error {
  color: var(--danger);
}
</style>
