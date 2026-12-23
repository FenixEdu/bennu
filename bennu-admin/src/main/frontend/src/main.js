import Vue from 'vue'
import App from '@/app/App.vue'
import router from '@/app/router.js'
import i18n, { applyLocale } from '@/shared/i18n.js'
import { contextPath } from '@/shared/api.js'
import store, { start } from '@/shared/store.js'
import ErrorBox from '@/shared/components/ErrorBox.vue'
import ObjectLink from '@/shared/components/ObjectLink.vue'
import ClassName from '@/shared/components/ClassName.vue'
import '@fontsource/source-sans-pro/latin-400.css'
import '@fontsource/source-sans-pro/latin-600.css'
import '@/shared/style.scss'

Vue.component('ErrorBox', ErrorBox)
Vue.component('ObjectLink', ObjectLink)
Vue.component('ClassName', ClassName)

// The user is known before the first render, for the page to be in the right language
start().then(() => applyLocale(store.me.locale), error => {
  applyLocale(navigator.language)
  store.startError = error
  store.loginUrl = `${contextPath}/login?callback=${encodeURIComponent(window.location.href)}`
}).then(() => new Vue({ el: '#app', router, i18n, render: h => h(App) }))
