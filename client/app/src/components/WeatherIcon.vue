<script setup>
/**
 * 天気予報のアイコン。services/weather.js の weatherIconName が返す
 * アイコン名に対応する FontAwesome アイコンを表示する。
 */
import IconSun from '@/components/icons/IconSun.vue';
import IconCloudSun from '@/components/icons/IconCloudSun.vue';
import IconCloud from '@/components/icons/IconCloud.vue';
import IconCloudRain from '@/components/icons/IconCloudRain.vue';
import IconCloudShowersHeavy from '@/components/icons/IconCloudShowersHeavy.vue';
import IconSnowflake from '@/components/icons/IconSnowflake.vue';
import IconSmog from '@/components/icons/IconSmog.vue';
import IconCloudBolt from '@/components/icons/IconCloudBolt.vue';

const props = defineProps({
  /** weatherIconName が返すアイコン名（不明値は曇りにフォールバック） */
  icon: {
    type: String,
    required: true,
  },
  size: {
    type: String,
    default: '0.8rem',
  },
});

const iconMap = {
  IconSun,
  IconCloudSun,
  IconCloud,
  IconCloudRain,
  IconCloudShowersHeavy,
  IconSnowflake,
  IconSmog,
  IconCloudBolt,
};
</script>

<template>
  <component :is="iconMap[props.icon] ?? IconCloud" :size="props.size" />
</template>
