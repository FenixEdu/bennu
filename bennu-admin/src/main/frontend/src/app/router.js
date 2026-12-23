import Vue from 'vue'
import VueRouter from 'vue-router'
import store from '@/shared/store.js'
import ObjectPage from '@/pages/ObjectPage.vue'
import ClassesPage from '@/pages/ClassesPage.vue'
import ClassPage from '@/pages/ClassPage.vue'
import AuditLogPage from '@/pages/AuditLogPage.vue'

Vue.use(VueRouter)

export default new VueRouter({
  // the server only knows the page itself
  mode: 'hash',
  routes: [
    { path: '/objects/:oid', component: ObjectPage, props: true },
    { path: '/classes', component: ClassesPage },
    { path: '/classes/:name', component: ClassPage, props: true },
    { path: '/audit-log', component: AuditLogPage },
    { path: '*', redirect: () => `/objects/${store.me ? store.me.root : 1}` }
  ],
  scrollBehavior: (to, from, saved) => saved || (to.path === from.path ? null : { x: 0, y: 0 })
})
