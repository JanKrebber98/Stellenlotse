<script setup>
import { onMounted } from 'vue'
import { RouterLink, RouterView } from 'vue-router'
import AsyncState from '@/components/AsyncState.vue'
import ToastMessage from '@/components/ToastMessage.vue'
import { useLookupsStore } from '@/stores/lookups.js'

const lookups = useLookupsStore()

// Dropdown-Werte einmal beim Start laden; alle Ansichten nutzen den Store
onMounted(() => lookups.load())

function retry() {
  lookups.load()
}
</script>

<template>
  <header class="app-header">
    <h1>Stellenlotse</h1>
    <nav class="tabs" aria-label="Bereiche">
      <!-- RouterLink setzt die Klasse router-link-active und aria-current="page" automatisch -->
      <RouterLink to="/jobs">Stellen</RouterLink>
      <RouterLink to="/applications">Bewerbungen</RouterLink>
    </nav>
  </header>

  <main>
    <AsyncState
      v-if="lookups.error || lookups.statuses.length === 0"
      :loading="lookups.loading"
      :error="lookups.error"
      loading-text="Wird gestartet …"
      @retry="retry"
    />
    <RouterView v-else />
  </main>

  <ToastMessage />
</template>
