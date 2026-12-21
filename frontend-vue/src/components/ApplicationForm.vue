<script setup>
import { computed, nextTick, reactive, ref, useTemplateRef } from 'vue'
import { NOTES_MAX_LENGTH, validateApplication, validateJob } from '@/lib/validation.js'

const props = defineProps({
  application: { type: Object, required: true },
  statusOptions: { type: Array, required: true },
  // true = Bewerbung auf eine neue Stelle: Firma, Titel, Ort, Kanal und Link werden mit abgefragt
  withJob: { type: Boolean, default: false },
  channels: { type: Array, default: () => [] },
  companyNames: { type: Array, default: () => [] },
  // Vorbelegung, z. B. { status: 'applied', appliedAt: '2026-12-02' } beim Statuswechsel aus der Liste
  presets: { type: Object, default: () => ({}) },
  serverErrors: { type: Object, default: () => ({}) },
  serverMessage: { type: String, default: '' },
  saving: { type: Boolean, default: false },
})
const emit = defineEmits(['submit', 'cancel'])

// Eigene Kopie der Werte: Das Formular ändert nie direkt die Daten der Elternkomponente
const form = reactive({
  status: props.application.status,
  appliedAt: props.application.appliedAt ?? '',
  responseAt: props.application.responseAt ?? '',
  notes: props.application.notes ?? '',
  ...props.presets,
})
const job = reactive({ companyName: '', jobTitle: '', location: '', channelId: '', url: '' })

function validate() {
  return { ...(props.withJob ? validateJob(job) : {}), ...validateApplication(form) }
}

// Fehler erst nach dem ersten Speichern-Versuch anzeigen, dann aber live bei jeder Eingabe
const submitted = ref(false)
const clientErrors = computed(() => (submitted.value ? validate() : {}))
// Fehler vom Server (z. B. Feldfehler der API) ergänzen die eigenen
const errors = computed(() => ({ ...props.serverErrors, ...clientErrors.value }))

const formRef = useTemplateRef('formRef')

async function submit() {
  submitted.value = true
  if (Object.keys(validate()).length > 0) {
    await nextTick() // warten, bis die Fehler im DOM stehen, dann erstes fehlerhaftes Feld fokussieren
    formRef.value?.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  // Leere Felder als null schicken, nicht als ''
  emit('submit', {
    ...(props.withJob
      ? {
          companyName: job.companyName.trim(),
          jobTitle: job.jobTitle.trim(),
          location: job.location.trim() || null,
          channelId: job.channelId || null,
          url: job.url.trim() || null,
        }
      : { jobId: props.application.jobId, contactId: props.application.contactId }),
    status: form.status,
    appliedAt: form.appliedAt || null,
    responseAt: form.responseAt || null,
    notes: form.notes.trim() || null,
  })
}
</script>

<template>
  <form ref="formRef" class="card form" novalidate @submit.prevent="submit">
    <template v-if="withJob">
      <div class="field">
        <label for="form-company-name">Firma (Pflicht)</label>
        <!-- datalist: schlägt vorhandene Firmen vor, erlaubt aber auch neue -->
        <input id="form-company-name" v-model="job.companyName" type="text" list="company-names" autocomplete="off" maxlength="200" :aria-invalid="!!errors.companyName" aria-describedby="error-companyName">
        <datalist id="company-names">
          <option v-for="name in companyNames" :key="name" :value="name"></option>
        </datalist>
        <p id="error-companyName" class="field-error">{{ errors.companyName }}</p>
      </div>
      <div class="field">
        <label for="form-job-title">Stelle (Pflicht)</label>
        <input id="form-job-title" v-model="job.jobTitle" type="text" maxlength="300" :aria-invalid="!!errors.jobTitle" aria-describedby="error-jobTitle">
        <p id="error-jobTitle" class="field-error">{{ errors.jobTitle }}</p>
      </div>
      <div class="field">
        <label for="form-location">Ort</label>
        <input id="form-location" v-model="job.location" type="text" maxlength="200" :aria-invalid="!!errors.location" aria-describedby="error-location">
        <p id="error-location" class="field-error">{{ errors.location }}</p>
      </div>
      <div class="field">
        <label for="form-channel">Kanal</label>
        <select id="form-channel" v-model="job.channelId" :aria-invalid="!!errors.channelId" aria-describedby="error-channelId">
          <option value="">Keine Angabe</option>
          <option v-for="channel in channels" :key="channel.id" :value="channel.id">{{ channel.name }}</option>
        </select>
        <p id="error-channelId" class="field-error">{{ errors.channelId }}</p>
      </div>
      <div class="field">
        <label for="form-url">Link zur Anzeige</label>
        <input id="form-url" v-model="job.url" type="url" placeholder="https://…" maxlength="2000" :aria-invalid="!!errors.url" aria-describedby="error-url">
        <p id="error-url" class="field-error">{{ errors.url }}</p>
      </div>
    </template>
    <div class="field">
      <label for="form-status">Status</label>
      <select id="form-status" v-model="form.status" :aria-invalid="!!errors.status" aria-describedby="error-status">
        <option v-for="option in statusOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
      <p id="error-status" class="field-error">{{ errors.status }}</p>
    </div>
    <div class="field">
      <label for="form-applied-at">Beworben am</label>
      <input id="form-applied-at" v-model="form.appliedAt" type="date" :aria-invalid="!!errors.appliedAt" aria-describedby="error-appliedAt">
      <p id="error-appliedAt" class="field-error">{{ errors.appliedAt }}</p>
    </div>
    <div class="field">
      <label for="form-response-at">Antwort am</label>
      <input id="form-response-at" v-model="form.responseAt" type="date" :aria-invalid="!!errors.responseAt" aria-describedby="error-responseAt">
      <p id="error-responseAt" class="field-error">{{ errors.responseAt }}</p>
    </div>
    <div class="field">
      <label for="form-notes">Notizen</label>
      <textarea id="form-notes" v-model="form.notes" rows="4" :maxlength="NOTES_MAX_LENGTH" :aria-invalid="!!errors.notes" aria-describedby="error-notes"></textarea>
      <p id="error-notes" class="field-error">{{ errors.notes }}</p>
    </div>

    <p v-if="serverMessage" class="form-error" role="alert">{{ serverMessage }}</p>

    <div class="actions">
      <button type="submit" class="primary" :disabled="saving">{{ saving ? 'Wird gespeichert …' : 'Speichern' }}</button>
      <button type="button" @click="emit('cancel')">Abbrechen</button>
    </div>
  </form>
</template>
