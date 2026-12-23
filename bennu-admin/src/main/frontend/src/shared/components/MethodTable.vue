<template>
  <div class="table-wrap">
    <table v-if="methods.length">
      <tbody>
        <tr v-for="method in methods" :key="method.signature">
          <td>
            <strong>{{ method.name }}</strong><span class="mono">(<template v-for="(parameter, i) in method.parameters"><template v-if="i">, </template><class-name :key="i" :name="parameter.type" /><template v-if="parameter.name"> {{ parameter.name }}</template></template>)</span>
            <span v-if="method.returns" class="mono muted"> → <class-name :name="method.returns" /></span>
          </td>
          <td>
            <span class="badge" :class="{ ok: method.visibility === 'public', warn: method.visibility !== 'public' }">{{ method.visibility }}</span>
            <span class="muted"><class-name :name="method.declaredIn" /></span>
          </td>
          <td class="actions">
            <span v-if="!method.supported" class="muted">{{ $t('methods.unsupported') }}</span>
            <button v-else-if="editing" type="button" class="btn small secondary" @click="$emit('invoke', method)">{{ $t(action) }}</button>
          </td>
        </tr>
      </tbody>
    </table>
    <p v-else class="muted">{{ $t('common.none') }}</p>
  </div>
</template>

<script>
import store from '@/shared/store.js'

export default {
  name: 'MethodTable',
  props: { methods: { type: Array, required: true }, action: { type: String, default: 'methods.invoke' } },
  computed: { editing () { return Boolean(store.session) } }
}
</script>
