<template>
  <div v-if="notice" class="alert" :class="kind" role="status">
    <div class="row spread">
      <span>{{ $t(`notice.${notice.kind}`) }}</span>
      <button type="button" class="link" @click="store.notice = null">{{ $t('common.close') }}</button>
    </div>
    <p v-if="notice.detail" class="mono">{{ notice.detail }}</p>
    <details v-if="notice.operations.length">
      <summary>{{ $t('notice.lostOperations') }}</summary>
      <operation-list :operations="notice.operations" />
    </details>
  </div>
</template>

<script>
import store from '@/shared/store.js'
import OperationList from '@/shared/components/OperationList.vue'

const KINDS = { committed: 'ok', aborted: 'info' }

/** How the last edit session ended. */
export default {
  name: 'NoticeBox',
  components: { OperationList },
  data: () => ({ store }),
  computed: {
    notice () { return store.notice },
    kind () { return KINDS[this.notice.kind] || 'error' }
  }
}
</script>
