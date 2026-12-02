<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import ApplicationForm from '@/components/ApplicationForm.vue'
import AsyncState from '@/components/AsyncState.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import { useToast } from '@/composables/useToast.js'
import { ApiError, getApplication, updateApplication } from '@/lib/api.js'
import { useLookupsStore } from '@/stores/lookups.js'

// Die id kommt vom Router als Prop (siehe router/index.js)
const props = defineProps({
  id: { type: Number, required: true },
})

const route = useRoute()
const router = useRouter()
const lookups = useLookupsStore()
const { show } = useToast()

const application = ref(null)
const loading = ref(false)
const error = ref(null)
const saving = ref(false)
const serverErrors = ref({})
const serverMessage = ref('')

// Vorbelegung aus der URL, wenn man aus der Liste per Statuswechsel hierher kommt
const presets = computed(() => {
  const values = {}
  if (route.query.status) values.status = route.query.status
  if (route.query.appliedAt && !application.value?.appliedAt) values.appliedAt = route.query.appliedAt
  return values
})
const hint = computed(() => (route.query.hint === 'missing-date'
  ? 'Für diesen Status fehlt das Bewerbungsdatum. Heute ist vorausgefüllt, bitte prüfen und speichern.'
  : ''))

async function load() {
  loading.value = true
  error.value = null
  try {
    application.value = await getApplication(props.id)
  } catch (e) {
    error.value = e.status === 404 ? `Bewerbung ${props.id} gibt es nicht (mehr).` : e.message
  } finally {
    loading.value = false
  }
}

// Wechselt man direkt von /applications/3 zu /applications/4, bleibt die Komponente bestehen:
// watch auf die id lädt dann trotzdem neu
watch(() => props.id, load, { immediate: true })

async function save(body) {
  saving.value = true
  serverErrors.value = {}
  serverMessage.value = ''
  try {
    await updateApplication(props.id, body)
    show('Bewerbung gespeichert.')
    router.push({ name: 'applications' })
  } catch (e) {
    if (e instanceof ApiError && e.fieldErrors.length > 0) {
      serverErrors.value = Object.fromEntries(e.fieldErrors.map((f) => [f.field, f.message]))
    }
    serverMessage.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <p><RouterLink :to="{ name: 'applications' }">‹ Zurück zur Liste</RouterLink></p>

  <AsyncState :loading="loading" :error="error" loading-text="Bewerbung wird geladen …" @retry="load">
    <template v-if="application">
      <h2 class="detail-title">
        {{ application.jobTitle }}
        <StatusBadge :status="application.status" />
      </h2>
      <p class="muted">{{ application.companyName }}<template v-if="application.contactName"> · Kontakt: {{ application.contactName }}</template></p>

      <p v-if="hint" class="hint" role="note">{{ hint }}</p>

      <!-- :key: Kommt eine andere Bewerbung, wird das Formular neu aufgebaut statt alte Werte zu behalten -->
      <ApplicationForm
        :key="application.id"
        :application="application"
        :status-options="lookups.statusOptions"
        :presets="presets"
        :server-errors="serverErrors"
        :server-message="serverMessage"
        :saving="saving"
        @submit="save"
        @cancel="router.push({ name: 'applications' })"
      />
    </template>
  </AsyncState>
</template>
