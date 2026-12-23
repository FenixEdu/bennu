<template>
  <div>
    <error-box :error="error" />
    <div class="table-wrap card">
      <table v-if="object.relationSlots.length">
        <thead><tr><th>{{ $t('common.name') }}</th><th>{{ $t('common.value') }}</th><th>{{ $t('common.type') }}</th><th v-if="editing" /></tr></thead>
        <tbody>
          <tr v-for="role in object.relationSlots" :key="role.name">
            <td>
              <strong>{{ role.name }}</strong>
              <div v-if="role.required" class="muted">{{ $t('common.required') }}</div>
            </td>
            <td>
              <span v-if="role.error" class="badge danger">{{ role.error }}</span>
              <value-view v-else :value="role.value" />
            </td>
            <td>
              <router-link class="mono" :to="`/classes/${role.type}`"><class-name :name="role.type" /></router-link>
              <span v-if="role.modifiers.includes('PROTECTED')" class="badge warn">protected</span>
            </td>
            <td v-if="editing" class="actions">
              <button type="button" class="btn small secondary" @click="edited = role">{{ $t('object.change') }}</button>
              <button v-if="role.value" type="button" class="btn small secondary" @click="clear(role)">{{ $t('object.clear') }}</button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">{{ $t('common.none') }}</p>
    </div>
    <value-dialog v-if="edited" :title="edited.name" :type="edited.type" :editor="{ kind: 'object', nullable: false }" :value="edited.value"
      :operation="{ operation: 'SET_RELATION', object: object.oid, field: edited.name }" @close="edited = null" />
  </div>
</template>

<script>
import store, { perform } from '@/shared/store.js'
import ValueView from '@/shared/components/ValueView.vue'
import ValueDialog from '@/shared/components/ValueDialog.vue'

export default {
  name: 'RelationsTab',
  components: { ValueView, ValueDialog },
  props: { object: { type: Object, required: true } },
  data: () => ({ edited: null, error: null }),
  computed: { editing () { return Boolean(store.session) } },
  methods: {
    async clear (role) {
      this.error = null
      try {
        await perform({ operation: 'SET_RELATION', object: this.object.oid, field: role.name, value: null })
      } catch (e) {
        this.error = e
      }
    }
  }
}
</script>
