import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue2'
import { resolve } from 'path'

// Writes the built files in ASCII only, escaping every other character. The servlet container may serve static text files as
// ISO-8859-1, which would garble the Portuguese text; ASCII reads the same in either encoding. (As in SIADAP.)
const hex = c => c.codePointAt(0).toString(16)
const escapers = {
  js: [/[^\x00-\x7f]/g, c => `\\u${c.charCodeAt(0).toString(16).padStart(4, '0')}`],
  css: [/[^\x00-\x7f]/gu, c => `\\${hex(c)} `],
  html: [/[^\x00-\x7f]/gu, c => `&#x${hex(c)};`]
}
const asciiOutput = () => ({
  name: 'bennu:ascii-output',
  enforce: 'post',
  generateBundle (_, bundle) {
    for (const file of Object.values(bundle)) {
      if (file.type === 'chunk') {
        file.code = file.code.replace(...escapers.js)
      } else {
        const kind = (file.fileName.match(/\.(css|html)$/) || [])[1]
        if (kind && typeof file.source === 'string') file.source = file.source.replace(...escapers[kind])
      }
    }
  }
})

export default defineConfig(({ mode }) => ({
  // relative, since the application may have any context path
  base: './',
  // the spaces between elements in different lines are part of the text
  plugins: [vue({ template: { compilerOptions: { whitespace: 'preserve' } } }), asciiOutput()],
  resolve: {
    extensions: ['.mjs', '.js', '.json', '.vue'],
    alias: { '@': resolve(import.meta.dirname, './src') }
  },
  build: { outDir: 'dist/', assetsDir: 'assets', target: ['es2020'], chunkSizeWarningLimit: 800 },
  server: {
    port: 8081,
    proxy: { '/api': { secure: false, target: loadEnv(mode, import.meta.dirname, ['VITE_']).VITE_BENNU_URL } }
  }
}))
