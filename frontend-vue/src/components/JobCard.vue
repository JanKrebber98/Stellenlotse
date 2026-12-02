<script setup>
// Eine Stelle. Die Karte legt selbst nichts an: Sie meldet nur "apply" nach oben.
// So bleibt sie einfach und lässt sich ohne API testen.
defineProps({
  job: { type: Object, required: true },
  busy: { type: Boolean, default: false },
})
defineEmits(['apply'])
</script>

<template>
  <article class="card job-card">
    <header>
      <h3>
        <!-- {{ }} gibt Text aus, nie HTML: Vue schützt automatisch vor XSS -->
        <a v-if="job.url" :href="job.url" target="_blank" rel="noopener noreferrer">{{ job.title }}</a>
        <template v-else>{{ job.title }}</template>
      </h3>
      <p class="muted">{{ job.companyName }}</p>
    </header>
    <dl class="facts">
      <div><dt>Ort</dt><dd>{{ job.location ?? '–' }}</dd></div>
      <div><dt>Kanal</dt><dd>{{ job.channel ?? '–' }}</dd></div>
      <div><dt>Kategorie</dt><dd>{{ job.roleCategory ?? '–' }}</dd></div>
      <div><dt>Bewerbungen</dt><dd><span class="badge">{{ job.applicationCount }}</span></dd></div>
    </dl>
    <footer>
      <span v-if="job.referenceNumber" class="muted small">Ref. {{ job.referenceNumber }}</span>
      <button type="button" class="small-button" :disabled="busy" @click="$emit('apply', job)">
        {{ busy ? 'Wird angelegt …' : 'Bewerbung anlegen' }}
      </button>
    </footer>
  </article>
</template>
