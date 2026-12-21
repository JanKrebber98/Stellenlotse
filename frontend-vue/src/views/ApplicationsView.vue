<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import ApplicationList from '@/components/ApplicationList.vue'
import AsyncState from '@/components/AsyncState.vue'
import { useToast } from '@/composables/useToast.js'
import { deleteApplication, getApplications, updateApplication } from '@/lib/api.js'
import { statusLabel } from '@/lib/labels.js'
import { today, validateApplication } from '@/lib/validation.js'
import { useLookupsStore } from '@/stores/lookups.js'

const route = useRoute()
const router = useRouter()
const lookups = useLookupsStore()
const { show } = useToast()

const applications = ref([])
const loading = ref(false)
const error = ref(null)

// Statusfilter in der URL (?status=applied), damit er beim Zurückkehren erhalten bleibt
const statusFilter = computed({
  get: () => route.query.status ?? '',
  set: (value) => router.push({ query: value ? { status: value } : {} }),
})

const emptyText = computed(() => (statusFilter.value
  ? `Keine Bewerbungen mit Status „${statusLabel(statusFilter.value)}“.`
  : 'Noch keine Bewerbungen. Unter „Stellen“ per Klick oder hier manuell eine anlegen.'))

async function load() {
  loading.value = true
  error.value = null
  try {
    applications.value = await getApplications(statusFilter.value)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// Neu laden, wenn sich der Filter in der URL ändert (nicht beim Verlassen der Seite)
watch(() => route.query.status, () => {
  if (route.name === 'applications') load()
}, { immediate: true })

/** Status direkt in der Liste ändern. Fehlt dafür das Datum, geht es ins Formular. */
async function changeStatus({ application, status }) {
  const body = {
    jobId: application.jobId,
    contactId: application.contactId,
    appliedAt: application.appliedAt,
    status,
    responseAt: application.responseAt,
    notes: application.notes,
  }
  if (Object.keys(validateApplication(body)).length > 0) {
    router.push({
      name: 'application-detail',
      params: { id: application.id },
      query: { status, appliedAt: today(), hint: 'missing-date' },
    })
    return
  }
  try {
    await updateApplication(application.id, body)
    show(`Status geändert: ${statusLabel(status)}`)
    await load()
  } catch (e) {
    show(`Nicht gespeichert: ${e.message}`, 'error')
  }
}

async function remove(application) {
  if (!window.confirm(`Bewerbung „${application.jobTitle}“ bei ${application.companyName} wirklich löschen?`)) {
    return
  }
  try {
    await deleteApplication(application.id)
    show('Bewerbung gelöscht.')
    await load()
  } catch (e) {
    show(`Nicht gelöscht: ${e.message}`, 'error')
  }
}
</script>

<template>
  <div class="filters">
    <div class="field">
      <label for="application-status-filter">Status</label>
      <!-- v-model auf ein computed mit get/set: Lesen aus der URL, Schreiben in die URL -->
      <select id="application-status-filter" v-model="statusFilter">
        <option value="">Alle Status</option>
        <option v-for="option in lookups.statusOptions" :key="option.value" :value="option.value">
          {{ option.label }}
        </option>
      </select>
    </div>
    <RouterLink class="button primary" :to="{ name: 'application-create' }">Bewerbung manuell anlegen</RouterLink>
  </div>

  <AsyncState
    :loading="loading"
    :error="error"
    :empty="applications.length === 0"
    loading-text="Bewerbungen werden geladen …"
    :empty-text="emptyText"
    @retry="load"
  >
    <ApplicationList
      :applications="applications"
      :status-options="lookups.statusOptions"
      @status-change="changeStatus"
      @delete="remove"
    />
  </AsyncState>
</template>
