<template>
  <div>
    <top-bar />
    <main v-if="store.me" class="container">
      <notice-box />
      <router-view />
    </main>
    <main v-else class="container">
      <div class="alert error">{{ $t('app.noAccess') }}</div>
      <error-box :error="store.startError" />
      <a class="btn" :href="store.loginUrl">{{ $t('app.login') }}</a>
    </main>
    <session-bar v-if="store.session" />
  </div>
</template>

<script>
import store from '@/shared/store.js'
import TopBar from '@/app/TopBar.vue'
import SessionBar from '@/app/SessionBar.vue'
import NoticeBox from '@/app/NoticeBox.vue'

export default {
  name: 'App',
  components: { TopBar, SessionBar, NoticeBox },
  data: () => ({ store })
}
</script>
