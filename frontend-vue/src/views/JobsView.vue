<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AsyncState from '@/components/AsyncState.vue'
import JobFilters from '@/components/JobFilters.vue'
import JobList from '@/components/JobList.vue'
import PaginationNav from '@/components/PaginationNav.vue'
import { useToast } from '@/composables/useToast.js'
import { createApplication, searchJobs } from '@/lib/api.js'

const PAGE_SIZE = 20

const route = useRoute()
const router = useRouter()
const { show } = useToast()

const result = ref(null)
const loading = ref(false)
const error = ref(null)
const busyJobId = ref(null)
let requestCounter = 0

// Die Filter stehen in der URL. computed leitet sie daraus ab: Die URL ist die einzige Quelle.
const filters = computed(() => ({
  query: route.query.query ?? '',
  location: route.query.location ?? '',
  channelId: route.query.channelId ?? '',
  roleCategoryId: route.query.roleCategoryId ?? '',
  notApplied: route.query.notApplied === 'true',
}))
const page = computed(() => Math.max(0, Number(route.query.page ?? 0) || 0))

async function load() {
  const requestId = ++requestCounter
  loading.value = true
  error.value = null
  try {
    const data = await searchJobs({ ...filters.value, page: page.value, size: PAGE_SIZE })
    if (requestId === requestCounter) {
      result.value = data
    }
  } catch (e) {
    if (requestId === requestCounter) {
      error.value = e.message
    }
  } finally {
    if (requestId === requestCounter) {
      loading.value = false
    }
  }
}

// Jede Änderung der URL (Suche, Seite, Zurück-Taste) lädt neu. immediate = auch beim ersten Öffnen.
// Beim Wechsel auf eine andere Seite ändert sich die URL, bevor diese Ansicht verschwindet:
// dann nicht mehr laden.
watch(() => route.query, () => {
  if (route.name === 'jobs') load()
}, { immediate: true })

/** Nur gesetzte Filter in die URL schreiben, damit sie kurz und lesbar bleibt. */
function toQuery(values, newPage) {
  const query = {}
  for (const [key, value] of Object.entries(values)) {
    if (value !== '' && value !== false && value !== null) {
      query[key] = String(value)
    }
  }
  if (newPage > 0) {
    query.page = String(newPage)
  }
  return query
}

function search(values) {
  router.push({ query: toQuery(values, 0) })
}

function changePage(newPage) {
  router.push({ query: toQuery(filters.value, newPage) })
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function apply(job) {
  busyJobId.value = job.id
  try {
    await createApplication({ jobId: job.id, status: 'planned' })
    show(`Bewerbung für „${job.title}“ angelegt (geplant).`)
    await load() // Anzahl der Bewerbungen aktualisieren
  } catch (e) {
    show(`Nicht angelegt: ${e.message}`, 'error')
  } finally {
    busyJobId.value = null
  }
}
</script>

<template>
  <JobFilters :filters="filters" @search="search" />

  <AsyncState
    :loading="loading && !result"
    :error="error"
    :empty="!!result && result.items.length === 0"
    loading-text="Stellen werden geladen …"
    empty-text="Keine Stellen gefunden. Filter ändern oder zurücksetzen."
    @retry="load"
  >
    <!-- Beim Nachladen bleibt die alte Liste sichtbar, nur leicht ausgegraut -->
    <div v-if="result" :class="{ refreshing: loading }" :aria-busy="loading">
      <JobList :jobs="result.items" :total-items="result.totalItems" :busy-job-id="busyJobId" @apply="apply" />
      <PaginationNav :page="result.page" :total-pages="result.totalPages" @change="changePage" />
    </div>
  </AsyncState>
</template>
