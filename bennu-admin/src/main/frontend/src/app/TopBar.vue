<template>
  <header class="site-header" @keydown.esc="close(true)">
    <router-link to="/" class="logo">
      <svg class="logo__icon" viewBox="0 0 28 28" aria-hidden="true">
        <defs>
          <linearGradient id="domain-browser-icon" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#2fb3eb" /><stop offset="1" stop-color="#0079b8" />
          </linearGradient>
        </defs>
        <rect width="28" height="28" rx="6.3" fill="url(#domain-browser-icon)" />
        <path d="M8 9.5 19.5 7.5M8 9.5 14 15M19.5 7.5 14 15M19.5 7.5 21 18.5M14 15 21 18.5M14 15 8.5 21M8.5 21 21 18.5" fill="none" stroke="#fff" stroke-width="1.3" />
        <g fill="#fff">
          <circle cx="8" cy="9.5" r="2.2" /><circle cx="19.5" cy="7.5" r="2.2" /><circle cx="14" cy="15" r="2.8" />
          <circle cx="21" cy="18.5" r="2.2" /><circle cx="8.5" cy="21" r="2.2" />
        </g>
      </svg>
      <span class="logo__app-name">Domain Browser</span>
    </router-link>

    <form v-if="me" class="site-header__search" role="search" @submit.prevent="go">
      <input v-model.trim="oid" :placeholder="$t('app.goTo')" :aria-label="$t('app.goTo')" size="18">
      <button class="btn secondary">{{ $t('app.go') }}</button>
    </form>
    <button v-if="me && !store.session" type="button" class="btn" :disabled="opening" @click="start">{{ $t('session.start') }}</button>

    <ul v-if="me" class="site-header__buttons">
      <!-- language -->
      <li class="dropdown">
        <button
          ref="langTrigger"
          type="button"
          class="icon-button"
          aria-haspopup="menu"
          :aria-expanded="String(open === 'lang')"
          :aria-label="$t('app.language')"
          :title="$t('app.language')"
          @click.stop="toggle('lang')"
        >
          <svg width="20" height="16" viewBox="0 0 20 16" aria-hidden="true">
            <path
              fill="currentColor"
              d="M9.399 9.399c-1.202-1.231-2.404-2.35-2.95-4.923h4.48V2.573h-4.48V0H4.48v2.573H0v1.903h4.48c0 .67.11.335 0 .67-.655 2.462-1.42 4.14-4.48 5.707l.656 1.902c2.95-1.566 4.48-3.468 5.136-5.706.656 1.678 1.749 3.02 2.951 4.252L9.4 9.399zM15.3 3.133h-2.514L8.306 16h1.967l1.312-3.804h5.136L18.033 16H20L15.3 3.133zm-3.17 7.049l1.967-5.147 1.968 5.147H12.13z"
            />
          </svg>
        </button>
        <div v-if="open === 'lang'" class="dropdown__panel dropdown__panel--lang" @click.stop>
          <ul role="menu" :aria-label="$t('app.language')">
            <li v-for="language in me.supportedLocales" :key="language.tag" role="none">
              <button
                type="button"
                role="menuitemradio"
                class="dropdown__item"
                :aria-checked="String(language === currentLanguage)"
                :disabled="changingLocale"
                @click="changeLocale(language)"
              >
                <span class="dropdown__check" aria-hidden="true">{{ language === currentLanguage ? '✓' : '' }}</span>
                {{ language.name }}
              </button>
            </li>
          </ul>
          <p class="dropdown__note">{{ $t('app.languageNote') }}</p>
        </div>
      </li>

      <!-- user -->
      <li class="dropdown">
        <button
          ref="userTrigger"
          type="button"
          class="user-button"
          aria-haspopup="menu"
          :aria-expanded="String(open === 'user')"
          :aria-label="$t('app.accountOf', { name: displayName })"
          :title="displayName"
          @click.stop="toggle('user')"
        >
          <span class="avatar">
            <img v-if="me.avatarUrl && !avatarFailed" :src="me.avatarUrl" alt="" @error="avatarFailed = true">
            <span v-else aria-hidden="true">{{ initials }}</span>
          </span>
          <svg class="chevron" width="12" height="12" viewBox="0 0 12 12" aria-hidden="true">
            <path d="M2.5 4.5 6 8l3.5-3.5" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
          </svg>
        </button>
        <div v-if="open === 'user'" class="dropdown__panel dropdown__panel--user" @click.stop>
          <div class="user-card">
            <span class="avatar avatar--lg">
              <img v-if="me.avatarUrl && !avatarFailed" :src="me.avatarUrl" alt="">
              <span v-else aria-hidden="true">{{ initials }}</span>
            </span>
            <div class="user-card__details">
              <p class="user-card__name">{{ displayName }}</p>
              <p class="user-card__username">{{ me.username }}</p>
            </div>
          </div>
          <div role="separator" />
          <ul role="menu" :aria-label="$t('app.account')">
            <li v-for="link in links" :key="link.to" role="none">
              <router-link role="menuitem" class="dropdown__item" :to="link.to" @click.native="close()">{{ $t(link.text) }}</router-link>
            </li>
            <li role="none"><a role="menuitem" class="dropdown__item" :href="portalUrl">{{ $t('app.portal') }}</a></li>
          </ul>
          <div role="separator" />
          <ul role="menu" :aria-label="$t('app.session')">
            <li role="none">
              <a role="menuitem" class="dropdown__item" :href="logoutUrl">
                <svg width="16" height="16" viewBox="0 0 16 16" aria-hidden="true">
                  <path
                    d="M6 2.5H3.5a1 1 0 0 0-1 1v9a1 1 0 0 0 1 1H6M10.5 11 13.5 8l-3-3M13.5 8H6"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.5"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
                {{ $t('app.logout') }}
              </a>
            </li>
          </ul>
        </div>
      </li>
    </ul>
    <error-box :error="error" />
  </header>
</template>

<script>
import api, { contextPath } from '@/shared/api.js'
import store, { openSession } from '@/shared/store.js'

/** Header of the application, in the manner of SIADAP: icon and name, language menu and the menu of the user (photo, name, links
 * and logout). */
export default {
  name: 'TopBar',
  data: () => ({
    store,
    oid: '',
    open: null,
    opening: false,
    avatarFailed: false,
    changingLocale: false,
    error: null,
    portalUrl: `${contextPath}/`,
    logoutUrl: `${contextPath}/logout`
  }),
  computed: {
    me () { return store.me },
    displayName () { return this.me.name || this.me.username },
    initials () {
      const parts = this.displayName.trim().split(/\s+/)
      return (parts[0][0] + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase()
    },
    currentLanguage () {
      const { locale, supportedLocales } = this.me
      const language = tag => tag.split('-')[0]
      return supportedLocales.find(l => l.tag === locale) || supportedLocales.find(l => language(l.tag) === language(locale))
    },
    links () {
      return [
        { to: `/objects/${this.me.root}`, text: 'app.root' },
        { to: '/classes', text: 'app.classes' },
        { to: '/audit-log', text: 'app.auditLog' }
      ]
    }
  },
  watch: { $route () { this.close() } },
  mounted () { document.addEventListener('click', this.onDocumentClick) },
  beforeDestroy () { document.removeEventListener('click', this.onDocumentClick) },
  methods: {
    toggle (menu) { this.open = this.open === menu ? null : menu },
    close (restoreFocus) {
      const was = this.open
      this.open = null
      if (restoreFocus && was) {
        const trigger = this.$refs[was === 'lang' ? 'langTrigger' : 'userTrigger']
        if (trigger) trigger.focus()
      }
    },
    onDocumentClick () { this.close() },
    go () {
      if (this.oid) this.$router.push(`/objects/${encodeURIComponent(this.oid)}`).catch(() => {})
      this.oid = ''
    },
    async start () {
      this.opening = true
      this.error = null
      try {
        await openSession()
      } catch (e) {
        this.error = e
      } finally {
        this.opening = false
      }
    },
    async changeLocale (language) {
      if (language === this.currentLanguage) {
        this.close()
        return
      }
      this.changingLocale = true
      try {
        await api.setLocale(language.tag)
        window.location.reload()
      } catch (e) {
        this.changingLocale = false
        this.close()
        window.alert(this.$t('app.languageError'))
      }
    }
  }
}
</script>

<style lang="scss" scoped>
$dark: #45555f;
$border: #dde3e7;
$primary: #009de0;

.site-header {
  position: sticky;
  top: 0;
  z-index: 110;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: .5rem 1.5rem;
  min-height: 4rem;
  padding: .5rem 2rem;
  background: #fff;
  border-bottom: 1px solid $border;
}

.logo {
  display: flex;
  align-items: center;
  gap: .75rem;
  color: $dark;
  text-decoration: none;
  &:hover { text-decoration: none; }
}
.logo__icon {
  display: flex;
  width: 2.25rem;
  height: 2.25rem;
}
.logo__app-name { font-size: 17px; font-weight: 600; }

.site-header__search { display: flex; gap: .5rem; margin-left: auto; }

.site-header__buttons {
  display: flex;
  align-items: center;
  gap: .75rem;
  margin: 0;
  padding: 0;
  list-style: none;
}

.dropdown { position: relative; }

.icon-button,
.user-button {
  display: flex;
  align-items: center;
  gap: .35rem;
  padding: .35rem;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #8f95a1;
  cursor: pointer;
  &:hover, &:focus-visible, &[aria-expanded="true"] { color: $primary; background: #eef2f5; }
  &:focus-visible { outline: 2px solid $primary; outline-offset: 1px; }
}
.icon-button { width: 2.5rem; height: 2.5rem; justify-content: center; }

.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 36px;
  height: 36px;
  overflow: hidden;
  border: 2px solid rgb(0 0 0 / 12%);
  border-radius: 50%;
  background: #e5ecf0;
  color: $dark;
  font-size: .8rem;
  font-weight: 600;
  img { width: 100%; height: 100%; object-fit: cover; }
  .user-button:hover &, .user-button:focus-visible &, .user-button[aria-expanded="true"] & { border-color: $primary; }
}
.avatar--lg { width: 48px; height: 48px; font-size: 1rem; }

.dropdown__panel {
  position: absolute;
  top: calc(100% + .5rem);
  right: 0;
  min-width: 14rem;
  padding: .5rem 0;
  background: #fff;
  border: 1px solid $border;
  border-radius: 8px;
  box-shadow: 0 8px 24px rgb(46 50 66 / 16%);
  ul { margin: 0; padding: 0; list-style: none; }
}
.dropdown__panel--user { min-width: 17rem; }
.dropdown__panel--lang { width: 17rem; }

.dropdown__item {
  display: flex;
  align-items: center;
  gap: .6rem;
  width: 100%;
  padding: .55rem 1rem;
  border: 0;
  background: none;
  color: $dark;
  font: inherit;
  text-align: left;
  cursor: pointer;
  &:hover, &:focus-visible, &[aria-current] { background: #eef2f5; color: $primary; text-decoration: none; }
  &[aria-checked="true"] { font-weight: 600; }
}
.dropdown__check { width: 1rem; color: $primary; }
.dropdown__note {
  margin: .25rem 0 0;
  white-space: normal;
  padding: .5rem 1rem 0;
  border-top: 1px solid $border;
  color: #717782;
  font-size: .8rem;
}

.user-card { display: flex; align-items: center; gap: .75rem; padding: .5rem 1rem 1rem; }
.user-card__details > p { margin: 0; }
.user-card__name { font-weight: 600; }
.user-card__username { color: #717782; font-size: .85rem; }

[role="separator"] { margin: .25rem 0; border-top: 1px solid $border; }
</style>
