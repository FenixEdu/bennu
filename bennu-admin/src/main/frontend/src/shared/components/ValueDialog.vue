<template>
  <modal-dialog :title="title" @close="$emit('close')" @submit="save">
    <p class="muted mono">{{ type }}</p>
    <value-editor :editor="editor" :value="value" @change="draft = $event" />
    <error-box :error="error" />
    <template #buttons>
      <button type="button" class="btn secondary" @click="$emit('close')">{{ $t('common.cancel') }}</button>
      <button class="btn" :disabled="saving || Boolean(draft.error)">{{ $t('common.save') }}</button>
    </template>
  </modal-dialog>
</template>

<script>
import ModalDialog from '@/shared/components/ModalDialog.vue'
import ValueEditor from '@/shared/components/ValueEditor.vue'
import { perform } from '@/shared/store.js'

/** Asks for a value, and performs an operation with it. */
export default {
  name: 'ValueDialog',
  components: { ModalDialog, ValueEditor },
  props: {
    title: { type: String, required: true },
    type: { type: String, required: true },
    editor: { type: Object, required: true },
    value: { type: null, default: null },
    operation: { type: Object, required: true }
  },
  data: () => ({ draft: { value: null, error: null }, saving: false, error: null }),
  methods: {
    async save () {
      if (this.draft.error) return
      this.saving = true
      this.error = null
      try {
        await perform({ ...this.operation, value: this.draft.value })
        this.$emit('close')
      } catch (e) {
        this.error = e
      } finally {
        this.saving = false
      }
    }
  }
}
</script>
