<template>
  <div>
    <input v-if="object.slots.length > 8" v-model="query" type="search" :placeholder="$t('common.search')" :aria-label="$t('common.search')">
    <div class="table-wrap card">
      <table v-if="slots.length">
        <thead><tr><th>{{ $t('common.name') }}</th><th>{{ $t('common.value') }}</th><th>{{ $t('common.type') }}</th><th v-if="editing" /></tr></thead>
        <tbody>
          <tr v-for="slot in slots" :key="slot.name">
            <td>
              <strong>{{ slot.name }}</strong>
              <div v-if="slot.required" class="muted">{{ $t('common.required') }}</div>
            </td>
            <td class="value">
              <span v-if="slot.error" class="badge danger">{{ slot.error }}</span>
              <span v-else-if="slot.size !== undefined">
                {{ $t('object.bytes', { count: slot.size }) }} <a :href="contentUrl(slot)">{{ $t('object.download') }}</a>
              </span>
              <div v-else class="copyable">
                <value-view :value="slot.value" />
                <copy-button v-if="textOf(slot.value)" :text="textOf(slot.value)" :label="$t('object.copyValue', { name: slot.name })" />
              </div>
            </td>
            <td>
              <span class="mono"><class-name :name="slot.type" /></span>
              <span v-if="slot.modifiers.includes('PROTECTED')" class="badge warn">protected</span>
            </td>
            <td v-if="editing" class="actions">
              <button v-if="slot.editor.kind" type="button" class="btn small secondary" :aria-label="`${$t('common.edit')} ${slot.name}`" @click="edited = slot">{{ $t('common.edit') }}</button>
              <span v-else class="muted">{{ $t('object.readOnly') }}</span>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">{{ $t('common.none') }}</p>
    </div>
    <value-dialog v-if="edited" :title="edited.name" :type="edited.type" :editor="edited.editor" :value="edited.value"
      :operation="{ operation: 'SET_SLOT', object: object.oid, field: edited.name }" @close="edited = null" />
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store, { sessionId } from '@/shared/store.js'
import CopyButton from '@/shared/components/CopyButton.vue'
import ValueView from '@/shared/components/ValueView.vue'
import ValueDialog from '@/shared/components/ValueDialog.vue'
import { textOf } from '@/shared/text.js'

export default {
  name: 'AttributesTab',
  components: { CopyButton, ValueView, ValueDialog },
  props: { object: { type: Object, required: true } },
  data: () => ({ query: '', edited: null }),
  computed: {
    editing () { return Boolean(store.session) },
    slots () {
      const query = this.query.trim().toLowerCase()
      return this.object.slots.filter(slot => `${slot.name} ${slot.type} ${JSON.stringify(slot.value)}`.toLowerCase().includes(query))
    }
  },
  methods: {
    contentUrl (slot) { return api.contentUrl(this.object.oid, slot.name, sessionId()) },
    // the whole value, even when only the beginning is shown
    textOf
  }
}
</script>

<style scoped>
.value { min-width: 16rem; overflow-wrap: anywhere; }
.copyable { display: flex; align-items: flex-start; gap: .4rem; }
.copyable > :last-child:not(:first-child) { flex: none; margin: -.2rem 0; }
</style>
