<script setup>
// Lade-, Fehler- und Leerzustand an einer Stelle. In Projekt 9 waren das drei Funktionen
// (showLoading, showError, showEmpty); hier entscheidet das Template anhand der Props.
defineProps({
  loading: { type: Boolean, default: false },
  error: { type: String, default: null },
  empty: { type: Boolean, default: false },
  loadingText: { type: String, default: 'Wird geladen …' },
  emptyText: { type: String, default: 'Keine Einträge.' },
})

defineEmits(['retry'])
</script>

<template>
  <div class="state" role="status" aria-live="polite">
    <div v-if="loading" class="loading">
      <span class="spinner" aria-hidden="true"></span>{{ loadingText }}
    </div>
    <div v-else-if="error" class="error-box">
      <strong>Fehler:</strong> {{ error }}
      <button type="button" @click="$emit('retry')">Erneut versuchen</button>
    </div>
    <p v-else-if="empty" class="empty">{{ emptyText }}</p>
  </div>
  <!-- Inhalt nur, wenn weder geladen wird noch ein Fehler da ist noch die Liste leer ist -->
  <slot v-if="!loading && !error && !empty" />
</template>
