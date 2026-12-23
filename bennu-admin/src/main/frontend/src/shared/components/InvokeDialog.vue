<template>
  <modal-dialog :title="method.name" @close="$emit('close')" @submit="invoke">
    <p class="muted mono">{{ method.signature }}<template v-if="method.returns"> → {{ method.returns }}</template></p>
    <template v-if="!done">
      <div v-for="(parameter, i) in method.parameters" :key="i" class="parameter">
        <label :for="`parameter-${i}`">
          {{ parameter.name || $t('methods.argument', { number: i + 1 }) }} <span class="muted"><class-name :name="parameter.type" /></span>
        </label>
        <value-editor :id="`parameter-${i}`" :editor="parameter" @change="$set(drafts, i, $event)" />
      </div>
    </template>
    <error-box :error="error" />
    <div v-if="done" class="alert ok" role="status">
      <strong>{{ $t('methods.done') }}</strong>
      <p v-if="result === null || result === undefined">{{ $t('methods.noResult') }}</p>
      <p v-else @click="followLink">{{ $t('methods.result') }}: <value-view :value="result" /></p>
    </div>
    <template #buttons>
      <button type="button" class="btn secondary" @click="$emit('close')">{{ $t(done ? 'common.close' : 'common.cancel') }}</button>
      <button v-if="!done" class="btn" :disabled="running || invalid">{{ $t(action) }}</button>
    </template>
  </modal-dialog>
</template>

<script>
import ModalDialog from '@/shared/components/ModalDialog.vue'
import ValueEditor from '@/shared/components/ValueEditor.vue'
import ValueView from '@/shared/components/ValueView.vue'
import { perform } from '@/shared/store.js'

/** Asks for the arguments of a method or constructor, invokes it and shows the result. */
export default {
  name: 'InvokeDialog',
  components: { ModalDialog, ValueEditor, ValueView },
  props: {
    method: { type: Object, required: true },
    // what to send besides the method and its arguments
    operation: { type: Object, required: true },
    action: { type: String, default: 'methods.invoke' }
  },
  data: () => ({ drafts: [], running: false, done: false, result: null, error: null }),
  computed: { invalid () { return this.drafts.some(draft => draft.error) } },
  methods: {
    async invoke () {
      if (this.done || this.invalid) return
      this.running = true
      this.error = null
      try {
        this.result = await perform({
          ...this.operation, method: this.method.signature, arguments: this.drafts.map(draft => draft.value)
        })
        this.done = true
      } catch (e) {
        this.error = e
      } finally {
        this.running = false
      }
    },
    followLink (event) { if (event.target.tagName === 'A') this.$emit('close') }
  }
}
</script>

<style scoped>
.parameter { margin: 1rem 0; }
</style>
