<template>
  <div class="table-wrap">
    <table>
      <thead>
        <tr>
          <th>{{ $t('audit.operation') }}</th><th>{{ $t('audit.object') }}</th><th>{{ $t('audit.field') }}</th>
          <th>{{ $t('audit.oldValue') }}</th><th>{{ $t('audit.newValue') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="(operation, i) in operations" :key="i">
          <td><span class="badge" :class="operation.error ? 'danger' : 'info'">{{ operation.operation }}</span></td>
          <td>
            <class-name :name="operation.type" />
            <router-link v-if="operation.object" :to="`/objects/${operation.object}`">{{ operation.object }}</router-link>
          </td>
          <td class="mono">{{ operation.field }}</td>
          <td><value-view :value="operation.oldValue" :limit="100" /></td>
          <td>
            <value-view :value="operation.newValue" :limit="100" />
            <div v-if="operation.error" class="error">{{ operation.error }}</div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script>
import ValueView from '@/shared/components/ValueView.vue'

export default {
  name: 'OperationList',
  components: { ValueView },
  props: { operations: { type: Array, required: true } }
}
</script>

<style scoped>
.error { color: #c22; overflow-wrap: anywhere; }
</style>
