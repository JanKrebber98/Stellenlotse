<script setup>
import { RouterLink } from 'vue-router'
import { formatDate } from '@/lib/labels.js'
import StatusBadge from './StatusBadge.vue'

defineProps({
  applications: { type: Array, required: true },
  statusOptions: { type: Array, required: true },
})
// Die Liste ändert selbst nichts an den Daten, sie meldet nur Wünsche nach oben
const emit = defineEmits(['status-change', 'delete'])

function onStatusChange(application, event) {
  const status = event.target.value
  // Auswahl sofort zurücksetzen: Erst wenn die Elternkomponente gespeichert und neu geladen
  // hat, zeigt die Liste den neuen Status. So zeigt sie nie etwas, das nicht gespeichert ist.
  event.target.value = application.status
  emit('status-change', { application, status })
}
</script>

<template>
  <div class="table-wrapper">
    <table>
      <caption>{{ applications.length }} Bewerbung(en)</caption>
      <thead>
        <tr>
          <th scope="col">Stelle / Firma</th>
          <th scope="col">Status</th>
          <th scope="col">Beworben am</th>
          <th scope="col">Antwort am</th>
          <th scope="col">Notizen</th>
          <th scope="col"><span class="visually-hidden">Aktionen</span></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="application in applications" :key="application.id">
          <td>
            <div>{{ application.jobTitle }}</div>
            <div class="muted small">{{ application.companyName }}</div>
          </td>
          <td class="status-cell">
            <StatusBadge :status="application.status" />
            <select
              :value="application.status"
              :aria-label="`Status von ${application.jobTitle} ändern`"
              @change="onStatusChange(application, $event)"
            >
              <option v-for="option in statusOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
          </td>
          <td>{{ formatDate(application.appliedAt) }}</td>
          <td>{{ formatDate(application.responseAt) }}</td>
          <td class="notes">{{ application.notes ?? '' }}</td>
          <td class="row-actions">
            <RouterLink class="button small-button" :to="{ name: 'application-detail', params: { id: application.id } }">
              Bearbeiten
            </RouterLink>
            <button type="button" class="small-button danger" @click="emit('delete', application)">Löschen</button>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
