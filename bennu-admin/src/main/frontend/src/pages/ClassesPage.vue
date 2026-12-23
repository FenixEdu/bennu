<template>
  <div>
    <h1>{{ $t('classes.title') }}</h1>
    <p><input v-model="query" type="search" :placeholder="$t('classes.filter')" :aria-label="$t('classes.filter')" size="40"></p>
    <error-box :error="error" />
    <p v-if="!classes && !error" class="muted">{{ $t('common.loading') }}</p>
    <template v-if="classes">
      <p class="muted">{{ $t('classes.count', { count: found.length }) }}</p>
      <div class="table-wrap card">
        <table>
          <tbody>
            <tr v-for="item in found.slice(0, limit)" :key="item.name">
              <td>
                <router-link :to="`/classes/${item.name}`"><strong><class-name :name="item.name" /></strong></router-link>
                <span v-if="item.abstract" class="badge">{{ $t('classes.abstract') }}</span>
              </td>
              <td class="muted mono">{{ item.name }}</td>
            </tr>
          </tbody>
        </table>
        <button v-if="found.length > limit" type="button" class="link" @click="limit += 100">{{ $t('common.more') }}</button>
      </div>
    </template>
  </div>
</template>

<script>
import api from '@/shared/api.js'

export default {
  name: 'ClassesPage',
  data: () => ({ classes: null, query: '', limit: 100, error: null }),
  computed: {
    found () {
      const words = this.query.trim().toLowerCase().split(/\s+/)
      return this.classes.filter(item => words.every(word => item.name.toLowerCase().includes(word)))
    }
  },
  async created () {
    try {
      this.classes = await api.classes()
    } catch (e) {
      this.error = e
    }
  }
}
</script>
