<script setup>
import JobCard from './JobCard.vue'

defineProps({
  jobs: { type: Array, required: true },
  totalItems: { type: Number, required: true },
  // id der Stelle, für die gerade eine Bewerbung angelegt wird
  busyJobId: { type: Number, default: null },
})
// Das Event von JobCard wird einfach weitergereicht
defineEmits(['apply'])
</script>

<template>
  <section aria-labelledby="job-list-title">
    <h2 id="job-list-title" class="list-title">{{ totalItems }} Stelle(n) gefunden</h2>
    <div class="card-grid">
      <!-- :key hilft Vue, Karten beim Neusortieren wiederzuerkennen statt sie neu zu bauen -->
      <JobCard
        v-for="job in jobs"
        :key="job.id"
        :job="job"
        :busy="busyJobId === job.id"
        @apply="$emit('apply', $event)"
      />
    </div>
  </section>
</template>
