// Pinia-Store für Dropdown-Werte (Kanäle, Kategorien, Status).
// Mehrere Ansichten brauchen sie; der Store lädt sie einmal und alle teilen dasselbe Ergebnis.

import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getApplicationStatuses, getChannels, getRoleCategories } from '@/lib/api.js'
import { statusLabel } from '@/lib/labels.js'

export const useLookupsStore = defineStore('lookups', () => {
  const channels = ref([])
  const roleCategories = ref([])
  const statuses = ref([])
  const loading = ref(false)
  const error = ref(null)
  let pending = null

  // computed: wird automatisch neu berechnet, wenn sich statuses ändert
  const statusOptions = computed(() => statuses.value.map((s) => ({ value: s, label: statusLabel(s) })))

  /** Lädt alle Werte parallel. Mehrfache Aufrufe teilen sich dieselbe laufende Anfrage. */
  function load() {
    if (statuses.value.length > 0) {
      return Promise.resolve()
    }
    if (pending) {
      return pending
    }
    loading.value = true
    error.value = null
    pending = Promise.all([getChannels(), getRoleCategories(), getApplicationStatuses()])
      .then(([c, r, s]) => {
        channels.value = c
        roleCategories.value = r
        statuses.value = s
      })
      .catch((e) => {
        error.value = e.message
      })
      .finally(() => {
        loading.value = false
        pending = null
      })
    return pending
  }

  return { channels, roleCategories, statuses, statusOptions, loading, error, load }
})
