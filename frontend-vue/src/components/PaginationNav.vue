<script setup>
// page beginnt bei 0 (wie die API), angezeigt wird ab 1
defineProps({
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
})
defineEmits(['change'])
</script>

<template>
  <nav v-if="totalPages > 1" class="paging" aria-label="Seiten">
    <button type="button" :disabled="page === 0" @click="$emit('change', page - 1)">‹ Zurück</button>
    <span>Seite {{ page + 1 }} von {{ totalPages }}</span>
    <button type="button" :disabled="page + 1 >= totalPages" @click="$emit('change', page + 1)">Weiter ›</button>
  </nav>
</template>
