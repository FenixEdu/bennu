<template>
  <dialog ref="dialog" :aria-label="title" @cancel.prevent="$emit('close')">
    <form @submit.prevent="$emit('submit')">
      <h2>{{ title }}</h2>
      <slot />
      <div class="row buttons"><slot name="buttons" /></div>
    </form>
  </dialog>
</template>

<script>
export default {
  name: 'ModalDialog',
  props: { title: { type: String, required: true } },
  mounted () { this.$refs.dialog.showModal() }
}
</script>

<style lang="scss" scoped>
dialog { width: min(44rem, calc(100vw - 2rem)); padding: 0 1.5rem 1.5rem; border: 0; border-radius: 8px; color: inherit; box-shadow: 0 12px 40px rgb(46 50 66 / 30%); }
dialog::backdrop { background: rgb(46 50 66 / 45%); }
h2 { overflow-wrap: anywhere; }
.buttons { justify-content: flex-end; margin-top: 1.4rem; }
</style>
