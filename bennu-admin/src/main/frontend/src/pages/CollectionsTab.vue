<template>
  <div>
    <div class="table-wrap card">
      <table v-if="object.relationSets.length">
        <thead><tr><th>{{ $t('common.name') }}</th><th>{{ $t('common.type') }}</th><th>{{ $t('object.objects') }}</th></tr></thead>
        <tbody>
          <tr v-for="role in object.relationSets" :key="role.name">
            <td><button type="button" class="link" :aria-expanded="String(selected === role.name)" @click="open(role)"><strong>{{ role.name }}</strong></button></td>
            <td>
              <router-link class="mono" :to="`/classes/${role.type}`"><class-name :name="role.type" /></router-link>
              <span v-if="role.modifiers.includes('PROTECTED')" class="badge warn">protected</span>
            </td>
            <td>
              <span v-if="counts[role.name] !== undefined">{{ counts[role.name] }}</span>
              <button v-else type="button" class="btn small secondary" @click="count(role)">{{ $t('object.count') }}</button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">{{ $t('common.none') }}</p>
    </div>
    <error-box :error="error" />
    <section v-if="selected" ref="collection" class="card">
      <div class="row spread">
        <h2>{{ selected }}</h2>
        <div class="row">
          <input v-model="query" type="search" :placeholder="$t('object.filterCollection')" :aria-label="$t('object.filterCollection')" @change="load(0)">
          <button v-if="editing" type="button" class="btn small" @click="adding = true">{{ $t('object.add') }}</button>
        </div>
      </div>
      <p v-if="!page" class="muted">{{ $t('common.loading') }}</p>
      <template v-else>
        <table>
          <tbody>
            <tr v-for="item in page.items" :key="item.oid">
              <td><object-link :object="item" /></td>
              <td v-if="editing" class="actions"><button type="button" class="btn small secondary" @click="remove(item)">{{ $t('object.remove') }}</button></td>
            </tr>
          </tbody>
        </table>
        <p v-if="!page.items.length" class="muted">{{ $t('common.none') }}</p>
        <div v-else class="row pages">
          <button type="button" class="btn small secondary" :disabled="skip === 0" @click="load(skip - limit)">{{ $t('common.previous') }}</button>
          <span>{{ $t('common.range', { from: skip + 1, to: skip + page.items.length, total: page.totalItems }) }}</span>
          <button type="button" class="btn small secondary" :disabled="skip + limit >= page.totalItems" @click="load(skip + limit)">{{ $t('common.next') }}</button>
        </div>
      </template>
    </section>
    <value-dialog v-if="adding" :title="`${$t('object.add')}: ${selected}`" :type="selectedType" :editor="{ kind: 'object', nullable: false }"
      :operation="{ operation: 'ADD', object: object.oid, field: selected }" @close="adding = false" />
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store, { perform, read } from '@/shared/store.js'
import ValueDialog from '@/shared/components/ValueDialog.vue'

export default {
  name: 'CollectionsTab',
  components: { ValueDialog },
  props: { object: { type: Object, required: true } },
  data: () => ({ selected: null, counts: {}, page: null, query: '', skip: 0, limit: 25, adding: false, error: null }),
  computed: {
    editing () { return Boolean(store.session) },
    version () { return store.version },
    selectedType () { return this.object.relationSets.find(role => role.name === this.selected).type }
  },
  watch: {
    version () {
      this.counts = {}
      if (this.selected) this.load(this.skip)
    }
  },
  methods: {
    async run (action) {
      this.error = null
      try {
        await action()
      } catch (e) {
        this.error = e
      }
    },
    count (role) {
      return this.run(async () => {
        const { size } = await read(session => api.relationCount(this.object.oid, role.name, session))
        this.$set(this.counts, role.name, size)
      })
    },
    async open (role) {
      this.selected = role.name
      this.query = ''
      this.page = null
      await this.load(0)
      await this.$nextTick()
      if (this.$refs.collection) this.$refs.collection.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
    },
    load (skip) {
      const role = this.selected
      const query = this.query
      return this.run(async () => {
        const page = await read(session => api.relation(this.object.oid, role, { query, skip, limit: this.limit, session }))
        if (role !== this.selected) return
        if (!page.items.length && skip > 0) return this.load(Math.max(0, skip - this.limit))
        this.skip = skip
        this.page = page
        if (!query) this.$set(this.counts, role, page.totalItems)
      })
    },
    remove (item) {
      return this.run(() => perform({ operation: 'REMOVE', object: this.object.oid, field: this.selected, value: item.oid }))
    }
  }
}
</script>

<style scoped>
h2 { margin: 0; }
.pages { margin-top: .8rem; }
</style>
