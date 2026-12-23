<template>
  <div class="editor">
    <span v-if="!editor.kind" class="muted">{{ $t('methods.onlyNull') }}</span>
    <template v-else>
      <!-- entering anything means that the value is no longer null -->
      <div class="input" :class="{ null: isNull }" @input="isNull = false" @change="isNull = false">
        <select v-if="options" :id="id" v-model="text">
          <option v-for="option in options" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
        <div v-else-if="editor.kind === 'localized'" class="locales">
          <label v-for="tag in locales" :key="tag">
            {{ tag }}
            <textarea v-model="localized[tag]" rows="2" />
          </label>
        </div>
        <template v-else-if="editor.kind === 'object'">
          <input :id="id" v-model.trim="text" :placeholder="$t('editor.oid')" autocomplete="off">
          <object-link v-if="target && !isNull" :object="target" />
        </template>
        <input v-else-if="editor.kind === 'binary'" :id="id" type="file" @change="readFile">
        <textarea v-else-if="multiline" :id="id" v-model="text" :class="{ mono: isJson }" :placeholder="editor.kind === 'list' ? '[ … ]' : ''" />
        <input v-else :id="id" v-model="text" :type="inputType" step="any" autocomplete="off">
      </div>
      <label v-if="editor.nullable" class="check"><input v-model="isNull" type="checkbox"> {{ $t('editor.null') }}</label>
    </template>
    <p v-if="error && touched" class="problem" role="alert">{{ error }}</p>
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store, { read } from '@/shared/store.js'

const INPUT_TYPES = { date: 'date', time: 'time', datetime: 'datetime-local' }

/**
 * Edits a value, according to the description of its type sent by the API. Emits { value, error } whenever it changes: there is an
 * error while what was entered can't be sent.
 */
export default {
  name: 'ValueEditor',
  props: {
    editor: { type: Object, required: true },
    value: { type: null, default: null },
    id: { type: String, default: undefined }
  },
  data () {
    const value = this.value
    const kind = this.editor.kind
    const missing = value === null || value === undefined
    let text = missing ? '' : String(value)
    if (kind === 'json' || kind === 'list') text = missing ? '' : JSON.stringify(value, null, 2)
    // the time of the server, without the offset (and without milliseconds, when there are none)
    if (kind === 'datetime') text = text.slice(0, 23).replace(/\.000$/, '')
    if (kind === 'time') text = text.replace(/\.000$/, '')
    if (kind === 'object') text = missing ? '' : (value.oid || String(value))
    if (kind === 'boolean' && missing) text = 'false'
    if (kind === 'enum' && missing) text = this.editor.options[0] || ''
    const locales = [...new Set([...store.me.supportedLocales.map(language => language.tag), ...Object.keys((kind === 'localized' && value) || {})])]
    return {
      isNull: !kind || (missing && this.editor.nullable),
      text,
      // decided at the start, not to change the input while typing
      multiline: kind === 'json' || kind === 'list' || (kind === 'string' && (text.length > 80 || text.includes('\n'))),
      locales,
      localized: Object.fromEntries(locales.map(tag => [tag, (kind === 'localized' && value && value[tag]) || ''])),
      target: null,
      fileContent: null,
      searchError: null,
      touched: false
    }
  },
  computed: {
    isJson () { return this.editor.kind === 'json' || this.editor.kind === 'list' },
    inputType () { return INPUT_TYPES[this.editor.kind] || 'text' },
    options () {
      if (this.editor.kind === 'boolean') return ['true', 'false'].map(value => ({ value, label: value }))
      return this.editor.kind === 'enum' ? this.editor.options.map(value => ({ value, label: value })) : null
    },
    parsed () {
      if (this.isNull) return { value: null, error: null }
      switch (this.editor.kind) {
        case 'json':
        case 'list':
          try {
            return { value: JSON.parse(this.text), error: null }
          } catch (e) {
            return { value: null, error: this.$t('editor.invalidJson') }
          }
        case 'localized':
          return { value: Object.fromEntries(Object.entries(this.localized).filter(entry => entry[1] !== '')), error: null }
        case 'binary':
          return { value: this.fileContent, error: this.fileContent === null ? this.$t('editor.file') : null }
        case 'object':
          return { value: this.text, error: this.target ? null : this.searchError || this.$t('editor.required') }
        case 'string':
          return { value: this.text, error: null }
        default:
          return { value: this.text, error: this.text === '' ? this.$t('editor.required') : null }
      }
    },
    error () { return this.parsed.error }
  },
  watch: {
    parsed: { immediate: true, handler (parsed) { this.$emit('change', parsed) } },
    isNull () { this.touched = true },
    text: {
      immediate: true,
      handler (text, before) {
        if (before !== undefined) this.touched = true
        if (this.editor.kind === 'object') this.findTarget(text)
      }
    }
  },
  methods: {
    async findTarget (oid) {
      this.target = null
      this.searchError = null
      if (!oid) return
      try {
        const target = await read(session => api.object(oid, session))
        if (oid === this.text) this.target = target
      } catch (e) {
        if (oid === this.text) this.searchError = this.$t('editor.notFound')
      }
    },
    readFile (event) {
      const file = event.target.files[0]
      this.fileContent = null
      this.touched = true
      if (!file) return
      const reader = new FileReader()
      reader.onload = () => { this.fileContent = reader.result.slice(reader.result.indexOf(',') + 1) }
      reader.readAsDataURL(file)
    }
  }
}
</script>

<style lang="scss" scoped>
.input { display: flex; flex-direction: column; gap: .3rem; margin-bottom: .25rem; }
.null { opacity: .55; &:focus-within { opacity: 1; } }
.locales { display: grid; gap: .4rem; textarea { min-height: 3rem; font-weight: 400; } }
.problem { margin: .2rem 0 0; color: #c22; font-size: .88rem; }
</style>
