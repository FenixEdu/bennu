<template>
  <div>
    <error-box :error="error" />
    <template v-if="description">
      <div class="card">
        <h1><class-name :name="name" /> <span v-if="description.abstract" class="badge">{{ $t('classes.abstract') }}</span></h1>
        <div class="mono muted">{{ name }}</div>
        <div v-if="description.superclass">{{ $t('object.extends') }} <router-link :to="`/classes/${description.superclass}`"><class-name :name="description.superclass" /></router-link></div>
        <div v-if="description.subclasses.length">
          {{ $t('classes.subclasses') }}:
          <template v-for="(subclass, i) in description.subclasses"><template v-if="i">, </template><router-link :key="subclass" :to="`/classes/${subclass}`"><class-name :name="subclass" /></router-link></template>
        </div>
      </div>

      <h2>{{ $t('classes.create') }}</h2>
      <p v-if="!editing" class="alert info">{{ $t('classes.startToCreate') }}</p>
      <h3>{{ $t('classes.constructors') }}</h3>
      <p v-if="description.abstract" class="muted">{{ $t('classes.noConstructors') }}</p>
      <method-table v-else class="card" :methods="description.constructors" action="classes.create" @invoke="open('CREATE', $event)" />
      <h3>{{ $t('classes.staticMethods') }}</h3>
      <method-table class="card" :methods="staticMethods" @invoke="open('INVOKE_STATIC', $event)" />

      <h2>{{ $t('classes.slots') }}</h2>
      <div class="table-wrap card">
        <table v-if="description.slots.length">
          <tbody>
            <tr v-for="slot in description.slots" :key="slot.name">
              <td><strong>{{ slot.name }}</strong></td><td class="mono"><class-name :name="slot.type" /></td>
              <td><span v-if="slot.required" class="badge">{{ $t('common.required') }}</span></td>
            </tr>
          </tbody>
        </table>
        <p v-else class="muted">{{ $t('common.none') }}</p>
      </div>
      <h2>{{ $t('classes.relations') }}</h2>
      <div class="table-wrap card">
        <table v-if="description.relations.length">
          <tbody>
            <tr v-for="role in description.relations" :key="role.name">
              <td><strong>{{ role.name }}</strong></td>
              <td><router-link class="mono" :to="`/classes/${role.type}`"><class-name :name="role.type" /></router-link></td>
              <td>
                <span v-if="role.many" class="badge info">{{ $t('classes.many') }}</span>
                <span v-if="role.required" class="badge">{{ $t('common.required') }}</span>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-else class="muted">{{ $t('common.none') }}</p>
      </div>
      <invoke-dialog v-if="invoked" :method="invoked.method" :operation="{ operation: invoked.operation, class: name }"
        :action="invoked.operation === 'CREATE' ? 'classes.create' : 'methods.invoke'" @close="invoked = null" />
    </template>
  </div>
</template>

<script>
import api from '@/shared/api.js'
import store from '@/shared/store.js'
import MethodTable from '@/shared/components/MethodTable.vue'
import InvokeDialog from '@/shared/components/InvokeDialog.vue'

export default {
  name: 'ClassPage',
  components: { MethodTable, InvokeDialog },
  props: { name: { type: String, required: true } },
  data: () => ({ description: null, invoked: null, error: null }),
  computed: {
    editing () { return Boolean(store.session) },
    staticMethods () { return this.description.staticMethods.filter(method => !method.generated) }
  },
  watch: {
    name: {
      immediate: true,
      async handler (name) {
        this.description = null
        this.error = null
        try {
          const description = await api.describeClass(name)
          if (name === this.name) this.description = description
        } catch (e) {
          this.error = e
        }
      }
    }
  },
  methods: { open (operation, method) { this.invoked = { operation, method } } }
}
</script>
