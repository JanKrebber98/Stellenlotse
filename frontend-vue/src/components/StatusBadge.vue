<script setup>
import { computed } from 'vue'
import { statusLabel } from '@/lib/labels.js'

const props = defineProps({
  status: { type: String, required: true },
})

const label = computed(() => statusLabel(props.status))
// Farbe je Status über die CSS-Klasse, z. B. status-badge--offer.
// Hinweis: Kein HTML-Kommentar vor dem <span> im Template, sonst hat die Komponente zwei
// Wurzelknoten und Klassen von außen (class="…") kommen nicht mehr an.
</script>

<template>
  <span class="status-badge" :class="`status-badge--${status}`">{{ label }}</span>
</template>
