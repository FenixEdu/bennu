<template>
  <span>
    <router-link :to="`/objects/${object.oid}`">{{ object.label || object.oid }}</router-link>
    <span class="muted"><class-name :name="object.type" /><template v-if="object.label"> · {{ object.oid }}</template></span>
  </span>
</template>

<script>
export default {
  name: 'ObjectLink',
  props: { object: { type: Object, required: true } }
}
</script>
