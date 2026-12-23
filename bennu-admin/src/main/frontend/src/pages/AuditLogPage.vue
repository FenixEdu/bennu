<template>
  <div>
    <div class="row spread">
      <h1>{{ $t('audit.title') }}</h1>
      <button type="button" class="btn" :disabled="verifying" @click="verify">{{ $t('audit.verify') }}</button>
    </div>
    <div v-if="verification" class="alert" :class="verification.valid ? 'ok' : 'error'" role="status">
      <strong>{{ verification.valid ? $t('audit.valid', { count: verification.entryCount }) : $t('audit.invalid') }}</strong>
      <ul v-if="!verification.valid">
        <li v-for="(problem, i) in verification.problems" :key="i">
          <router-link :to="`/objects/${problem.entry.oid}`">{{ $t('audit.number') }} {{ problem.entry.sequenceNumber }}</router-link>: {{ $t(`audit.problems.${problem.type}`) }}
        </li>
      </ul>
      <div v-if="verification.lastChecksum">{{ $t('audit.lastChecksum') }}: <span class="mono">{{ verification.lastChecksum }}</span></div>
      <div class="muted">{{ $t('audit.checksumNote') }}</div>
    </div>
    <form class="row filters" @submit.prevent="load(false)">
      <input v-model.trim="object" :placeholder="$t('editor.oid')" :aria-label="$t('editor.oid')">
      <input v-model.trim="username" :placeholder="$t('audit.username')" :aria-label="$t('audit.username')">
      <button class="btn secondary">{{ $t('common.search') }}</button>
    </form>
    <error-box :error="error" />
    <div class="table-wrap card">
      <table v-if="entries.length">
        <thead>
          <tr>
            <th>{{ $t('audit.number') }}</th><th>{{ $t('audit.when') }}</th><th>{{ $t('audit.who') }}</th><th>{{ $t('audit.operation') }}</th>
            <th>{{ $t('audit.object') }}</th><th>{{ $t('audit.field') }}</th><th>{{ $t('audit.oldValue') }}</th><th>{{ $t('audit.newValue') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="entry in entries" :key="entry.oid">
            <td :title="entry.checksum">{{ entry.sequenceNumber }}</td>
            <td class="when">{{ entry.recordedAt.slice(0, 19).replace('T', ' ') }}</td>
            <td>{{ entry.username }}</td>
            <td><span class="badge" :class="entry.operation.endsWith('_FAILED') ? 'danger' : 'info'">{{ entry.operation }}</span></td>
            <td><class-name :name="entry.type" /> <router-link v-if="entry.object" :to="`/objects/${entry.object}`">{{ entry.object }}</router-link></td>
            <td class="mono">{{ entry.field }}</td>
            <td><value-view :value="entry.oldValue" :limit="100" /></td>
            <td><value-view :value="entry.newValue" :limit="100" /></td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">{{ $t(loading ? 'common.loading' : 'common.none') }}</p>
      <button v-if="hasMore" type="button" class="link" :disabled="loading" @click="load(true)">{{ $t('common.more') }}</button>
    </div>
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store from '@/shared/store.js'
import ValueView from '@/shared/components/ValueView.vue'

export default {
  name: 'AuditLogPage',
  components: { ValueView },
  data: () => ({ entries: [], hasMore: false, object: '', username: '', loading: false, verifying: false, verification: null, error: null }),
  computed: { version () { return store.version } },
  watch: { version () { this.verification = null; this.load(false) } },
  created () { this.load(false) },
  methods: {
    async load (more) {
      this.loading = true
      this.error = null
      try {
        const before = more ? this.entries[this.entries.length - 1].sequenceNumber : undefined
        const page = await api.auditLog({ before, object: this.object || undefined, username: this.username || undefined })
        this.entries = more ? [...this.entries, ...page.items] : page.items
        this.hasMore = page.hasMore
      } catch (e) {
        this.error = e
      } finally {
        this.loading = false
      }
    },
    async verify () {
      this.verifying = true
      this.error = null
      try {
        this.verification = await api.verifyAuditLog()
      } catch (e) {
        this.error = e
      } finally {
        this.verifying = false
      }
    }
  }
}
</script>

<style scoped>
.filters { margin-top: 1rem; }
.when { white-space: nowrap; }
</style>
