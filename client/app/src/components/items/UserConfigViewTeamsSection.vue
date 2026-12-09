<script setup>
/**
 * UserConfigView の Teams カレンダー連携欄。
 * Microsoft Graph 連携の有効化（OAuth 認証）・無効化と認証状態の表示を担う。
 * 有効にするとカレンダー一覧に "Teams" カレンダーが現れ、
 * Microsoft 365 / Outlook の予定を読み取り専用で表示する。
 */
import { computed, onMounted } from 'vue';
import { useAuthStore } from '@/stores/auth.js';
import { useUserStore } from '@/stores/user.js';
import { useAuth } from '@/composables/useAuth.js';
import IconUserGroup from '@/components/icons/IconUserGroup.vue';
import IconXMark from '@/components/icons/IconXMark.vue';
import { buildBffAuthUrl } from '@/services/native-session.js';

const authStore = useAuthStore();
const userStore = useUserStore();
const auth = useAuth();

/** @type {ComputedRef<{ authorized: boolean, scopes: string[] }|undefined>} Microsoft アカウント側のカレンダースコープの認可状況 */
const grantInfo = computed(() => authStore.grantStatus?.microsoft);

onMounted(async () => {
  if (!authStore.isAuthenticated) return;
  userStore.setLoading(true, '認証状態を確認しています...');
  try {
    await auth.syncGrantStatus();
  } finally {
    userStore.setLoading(false);
  }
});

/** Teams カレンダー連携の有効化（Microsoft OAuth 認証へリダイレクト） */
function startMicrosoftAuth() {
  window.location.href = buildBffAuthUrl('/auth/microsoft');
}

/** Teams カレンダー連携を無効化し、保存済みの Microsoft トークンを破棄する */
async function disableTeamsCalendar() {
  const confirmed = await userStore.confirm({
    title: 'Teams カレンダー連携を無効化',
    message: 'Teams カレンダーの表示を無効にします。Microsoft 側の認可はそのまま残ります。',
  });
  if (!confirmed) return;
  userStore.setUseTeamsCalendar(false);
  auth.clearMicrosoftToken();
}
</script>

<template>
  <section class="config-section">
    <p class="hint">Microsoft 365 / Outlook (Teams) の予定をカレンダーへ読み取り専用で表示します. この設定はデバイスごとに適用され、他の端末には同期されません.</p>
    <p v-if="!authStore.isAuthenticated" class="hint">利用するには Google アカウントでログインしてください.</p>
    <p v-else-if="userStore.isLoading" class="hint">認証状態を確認しています...</p>
    <template v-else-if="userStore.useTeamsCalendar && authStore.isMicrosoftAuthorized">
      <p class="hint">このデバイスで Teams カレンダー連携は有効です. カレンダー一覧に "Teams" が表示されます.</p>
      <button type="button" class="clear-cache-button" @click="disableTeamsCalendar"><IconXMark />無効にする</button>
    </template>
    <template v-else>
      <p v-if="!userStore.useTeamsCalendar && grantInfo?.authorized" class="hint">Microsoft アカウント側では認可済みです.</p>
      <p v-if="userStore.useTeamsCalendar" class="hint">認証が切れています. 再度認証してください.</p>
      <button type="button" class="clear-cache-button" @click="startMicrosoftAuth"><IconUserGroup />{{ userStore.useTeamsCalendar ? '再認証' : '有効化' }}</button>
    </template>
  </section>
</template>

<style lang="scss" scoped>
.hint {
  font-size: var(--text-size-xs);
}
.clear-cache-button {
  align-self: flex-start;
  gap: var(--space-xs);
  padding: var(--space-xs) var(--space-sm);
  border: 1px solid var(--border);
  border-radius: var(--border-radius);

  &:hover {
    background-color: var(--bg-2);
  }
}
</style>
