<template>
  <section class="bar" :aria-label="$t('session.open')">
    <div v-if="reviewing" class="review">
      <p class="muted">{{ $t('session.rawWarning') }}</p>
      <operation-list v-if="operations.length" :operations="operations" />
      <p v-else>{{ $t('session.empty') }}</p>
    </div>
    <error-box :error="error" />
    <div class="row spread">
      <div class="row">
        <strong>{{ $t('session.open') }}</strong>
        <span class="badge info">{{ $tc('session.changes', operations.length, { count: operations.length }) }}</span>
        <span v-if="failures" class="badge danger">{{ $tc('session.failures', failures, { count: failures }) }}</span>
        <span class="muted">{{ $t('session.timeout', { minutes: store.session.timeoutMinutes }) }}</span>
      </div>
      <div class="row">
        <button type="button" class="btn secondary" :aria-expanded="String(reviewing)" @click="reviewing = !reviewing">{{ $t(reviewing ? 'session.hide' : 'session.review') }}</button>
        <button type="button" class="btn danger" :disabled="ending" @click="discard">{{ $t('session.abort') }}</button>
        <button type="button" class="btn" :disabled="ending || !operations.length" @click="save">{{ $t('session.commit') }}</button>
      </div>
    </div>
  </section>
</template>

<script>
import store, { abort, commit } from '@/shared/store.js'
import OperationList from '@/shared/components/OperationList.vue'

export default {
  name: 'SessionBar',
  components: { OperationList },
  data: () => ({ store, reviewing: false, ending: false, error: null }),
  computed: {
    operations () { return store.session.operations },
    failures () { return this.operations.filter(operation => operation.error).length }
  },
  watch: { $route () { this.reviewing = false } },
  methods: {
    async save () {
      // the changes are always seen before being committed
      if (!this.reviewing) {
        this.reviewing = true
        return
      }
      if (this.failures && !window.confirm(this.$t('session.confirmFailures'))) return
      await this.end(() => commit(this.failures > 0))
    },
    async discard () {
      if (this.operations.length && !window.confirm(this.$t('session.confirmAbort'))) return
      await this.end(abort)
    },
    async end (action) {
      this.ending = true
      this.error = null
      try {
        await action()
      } catch (e) {
        this.error = e
      } finally {
        this.ending = false
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.bar { position: fixed; inset: auto 0 0; z-index: 10; padding: .8rem 2rem; background: #fff; border-top: 3px solid #f29d00; box-shadow: 0 -4px 16px rgb(46 50 66 / 12%); }
.review { max-height: 50vh; overflow: auto; margin-bottom: .8rem; }
</style>
