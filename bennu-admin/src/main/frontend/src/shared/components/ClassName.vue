<template>
  <span :title="name">{{ simpleName }}</span>
</template>

<script>
/** The name of a Java type without the packages, which are shown on hover. */
export default {
  name: 'ClassName',
  props: { name: { type: String, required: true } },
  computed: { simpleName () { return this.name.replace(/[\w$]+\./g, '') } }
}
</script>
