<template>
  <span v-if="value === null || value === undefined" class="muted">null</span>
  <object-link v-else-if="isReference" :object="value" />
  <ul v-else-if="isListOfObjects">
    <li v-for="(item, i) in value" :key="i"><value-view :value="item" /></li>
  </ul>
  <span v-else>
    <span :class="{ mono: isJson, pre: true }">{{ shown }}</span>
    <button v-if="text.length > limit" type="button" class="link" @click="expanded = !expanded">
      {{ $t(expanded ? 'common.less' : 'common.more') }}
    </button>
    <span v-if="text === ''" class="muted">""</span>
  </span>
</template>

<script>
const isReference = value => Boolean(value && typeof value === 'object' && value.oid && value.type && 'label' in value)

/** Any value sent by the API: text, JSON, a reference to an object, or a list of them. */
export default {
  name: 'ValueView',
  props: { value: { type: null, default: null }, limit: { type: Number, default: 200 } },
  data: () => ({ expanded: false }),
  computed: {
    isReference () { return isReference(this.value) },
    isListOfObjects () { return Array.isArray(this.value) && this.value.some(isReference) },
    isJson () { return typeof this.value === 'object' },
    text () { return this.isJson ? JSON.stringify(this.value, null, 2) : String(this.value) },
    shown () { return this.expanded || this.text.length <= this.limit ? this.text : this.text.slice(0, this.limit) + '…' }
  }
}
</script>
