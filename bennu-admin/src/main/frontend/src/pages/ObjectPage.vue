<template>
  <div>
    <nav v-if="trail.length > 1" class="trail muted" :aria-label="$t('app.trail')">
      <template v-for="(item, i) in trail">
        <span v-if="i" :key="`${item.oid}-separator`" aria-hidden="true">›</span>
        <router-link :key="item.oid" :to="`/objects/${item.oid}`" :title="item.oid">{{ item.label || simpleName(item.type) }}</router-link>
      </template>
    </nav>
    <error-box :error="error" />
    <p v-if="!object && !error" class="muted">{{ $t('common.loading') }}</p>
    <template v-if="object">
      <div class="card">
        <div class="row spread">
          <h1>{{ object.label || simpleName(object.type) }}</h1>
          <button v-if="editing && object.deletable" type="button" class="btn danger" @click="remove">{{ $t('object.delete') }}</button>
        </div>
        <div class="row">
          <router-link class="mono" :to="`/classes/${object.type}`">{{ object.type }}</router-link>
          <span class="badge info mono">{{ object.oid }}</span>
          <button type="button" class="copy" :aria-label="$t('object.copyOid')" :title="$t(copied ? 'common.copied' : 'object.copyOid')" @click="copy">
            <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path v-if="copied" d="m3 8.5 3.3 3.3L13 4.8" />
              <path v-else d="M7 5.5h5a1.5 1.5 0 0 1 1.5 1.5v5a1.5 1.5 0 0 1-1.5 1.5H7A1.5 1.5 0 0 1 5.5 12V7A1.5 1.5 0 0 1 7 5.5zM10.500 5.5V4A1.5 1.5 0 0 0 9 2.5H4A1.5 1.5 0 0 0 2.5 4v5A1.5 1.5 0 0 0 4 10.500h1.5" />
            </svg>
          </button>
          <span class="sr-only" role="status">{{ copied ? $t('common.copied') : '' }}</span>
        </div>
        <div v-if="object.superclasses.length" class="muted">
          {{ $t('object.extends') }}
          <template v-for="(name, i) in object.superclasses"><template v-if="i"> › </template><router-link :key="name" :to="`/classes/${name}`"><class-name :name="name" /></router-link></template>
        </div>
      </div>
      <div class="tabs" role="tablist">
        <button v-for="item in tabs" :key="item.name" type="button" role="tab" :aria-selected="String(tab === item.name)" @click="chosenTab = item.name">
          {{ $t(`object.${item.name}`) }} <span v-if="item.count !== undefined" class="badge">{{ item.count }}</span>
        </button>
      </div>
      <component :is="`${tab}-tab`" :key="`${object.oid}-${tab}`" :object="object" role="tabpanel" />
    </template>
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store, { perform, read, visit } from '@/shared/store.js'
import AttributesTab from '@/pages/AttributesTab.vue'
import RelationsTab from '@/pages/RelationsTab.vue'
import CollectionsTab from '@/pages/CollectionsTab.vue'
import MethodsTab from '@/pages/MethodsTab.vue'

export default {
  name: 'ObjectPage',
  components: { AttributesTab, RelationsTab, CollectionsTab, MethodsTab },
  props: { oid: { type: String, required: true } },
  data: () => ({ object: null, error: null, chosenTab: 'attributes', copied: false }),
  computed: {
    editing () { return Boolean(store.session) },
    trail () { return store.trail },
    version () { return store.version },
    // some objects, like the root, have nothing but relations
    tab () {
      const isEmpty = name => (this.tabs.find(tab => tab.name === name).count === 0)
      if (!isEmpty(this.chosenTab)) return this.chosenTab
      return ['attributes', 'relations', 'collections'].find(name => !isEmpty(name)) || this.chosenTab
    },
    tabs () {
      return [
        { name: 'attributes', count: this.object.slots.length },
        { name: 'relations', count: this.object.relationSlots.length },
        { name: 'collections', count: this.object.relationSets.length },
        { name: 'methods' }
      ]
    }
  },
  watch: {
    oid: { immediate: true, handler () { this.object = null; this.load() } },
    version () { this.load() }
  },
  methods: {
    simpleName: name => name.slice(name.lastIndexOf('.') + 1),
    async load () {
      const oid = this.oid
      try {
        const object = await read(session => api.object(oid, session))
        if (oid !== this.oid) return
        this.error = null
        this.object = object
        visit(object)
      } catch (e) {
        if (oid === this.oid) {
          this.object = null
          this.error = e
        }
      }
    },
    async remove () {
      if (!window.confirm(this.$t('object.confirmDelete'))) return
      try {
        await perform({ operation: 'DELETE', object: this.oid })
      } catch (e) {
        this.error = e
      }
    },
    async copy () {
      await navigator.clipboard.writeText(this.object.oid)
      this.copied = true
      setTimeout(() => { this.copied = false }, 1500)
    }
  }
}
</script>

<style lang="scss" scoped>
.copy { display: inline-flex; padding: .3rem; border: 0; border-radius: 4px; background: none; color: #65747d; cursor: pointer;
  &:hover, &:focus-visible { color: #007db3; background: #eef2f5; } }
.trail { display: flex; flex-wrap: wrap; gap: .4rem; }
</style>
