<template>
  <span>
    <button type="button" class="copy" :aria-label="label" :title="copied ? $t('common.copied') : label" @click="copy">
      <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      <path v-if="copied" d="m3 8.5 3.3 3.3L13 4.8" />
      <path v-else d="M7 5.5h5a1.5 1.5 0 0 1 1.5 1.5v5a1.5 1.5 0 0 1-1.5 1.5H7A1.5 1.5 0 0 1 5.5 12V7A1.5 1.5 0 0 1 7 5.5zM10.500 5.5V4A1.5 1.5 0 0 0 9 2.5H4A1.5 1.5 0 0 0 2.5 4v5A1.5 1.5 0 0 0 4 10.500h1.5" />
    </svg>
    </button>
    <span class="sr-only" role="status">{{ copied ? $t('common.copied') : '' }}</span>
  </span>
</template>

<script>
/** The clipboard API only exists in secure pages (https or localhost). */
function copyWithSelection (text) {
  const area = document.createElement('textarea')
  area.value = text
  area.style.position = 'fixed'
  area.style.opacity = '0'
  document.body.appendChild(area)
  area.select()
  try {
    return document.execCommand('copy')
  } finally {
    area.remove()
  }
}

/** Copies a text to the clipboard. The icon changes for a moment, to show that it was copied. */
export default {
  name: 'CopyButton',
  props: { text: { type: String, required: true }, label: { type: String, required: true } },
  data: () => ({ copied: false }),
  methods: {
    async copy (event) {
      const button = event.currentTarget
      if (navigator.clipboard) {
        await navigator.clipboard.writeText(this.text)
      } else {
        const done = copyWithSelection(this.text)
        button.focus()
        if (!done) return
      }
      this.copied = true
      setTimeout(() => { this.copied = false }, 1500)
    }
  }
}
</script>

<style lang="scss" scoped>
.copy { display: inline-flex; padding: .3rem; border: 0; border-radius: 4px; background: none; color: #65747d; cursor: pointer;
  &:hover, &:focus-visible { color: #007db3; background: #eef2f5; } }
</style>
