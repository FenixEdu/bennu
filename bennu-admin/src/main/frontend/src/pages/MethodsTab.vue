<template>
  <div>
    <p v-if="!editing" class="alert info">{{ $t('methods.startToInvoke') }}</p>
    <div class="row">
      <input v-model="query" type="search" :placeholder="$t('common.search')" :aria-label="$t('common.search')">
      <label class="check"><input v-model="showGenerated" type="checkbox"> {{ $t('methods.generated') }}</label>
    </div>
    <error-box :error="error" />
    <method-table v-if="methods" class="card" :methods="shown" @invoke="invoked = $event" />
    <p v-else-if="!error" class="muted">{{ $t('common.loading') }}</p>
    <invoke-dialog v-if="invoked" :method="invoked" :operation="{ operation: 'INVOKE', object: object.oid }" @close="invoked = null" />
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store, { read } from '@/shared/store.js'
import MethodTable from '@/shared/components/MethodTable.vue'
import InvokeDialog from '@/shared/components/InvokeDialog.vue'

export default {
  name: 'MethodsTab',
  components: { MethodTable, InvokeDialog },
  props: { object: { type: Object, required: true } },
  data: () => ({ methods: null, query: '', showGenerated: false, invoked: null, error: null }),
  computed: {
    editing () { return Boolean(store.session) },
    shown () {
      const query = this.query.trim().toLowerCase()
      return this.methods.filter(method => (this.showGenerated || !method.generated) && method.signature.toLowerCase().includes(query))
    }
  },
  async created () {
    try {
      this.methods = await read(session => api.methods(this.object.oid, session))
    } catch (e) {
      this.error = e
    }
  }
}
</script>
