<template>
  <div v-if="error" class="alert error" role="alert">{{ text }}</div>
</template>

<script>
import { describeError } from '@/shared/i18n.js'

export default {
  name: 'ErrorBox',
  props: { error: { type: Error, default: null } },
  computed: { text () { return describeError(this.error) } }
}
</script>
