<script setup>
import { computed, nextTick, reactive, ref, useTemplateRef } from 'vue'
import { NOTES_MAX_LENGTH, validateApplication } from '@/lib/validation.js'

const props = defineProps({
  application: { type: Object, required: true },
  statusOptions: { type: Array, required: true },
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

// Fehler erst nach dem ersten Speichern-Versuch anzeigen, dann aber live bei jeder Eingabe
const submitted = ref(false)
const clientErrors = computed(() => (submitted.value ? validateApplication(form) : {}))
// Fehler vom Server (z. B. Feldfehler der API) ergänzen die eigenen
const errors = computed(() => ({ ...props.serverErrors, ...clientErrors.value }))

const formRef = useTemplateRef('formRef')

async function submit() {
  submitted.value = true
  if (Object.keys(validateApplication(form)).length > 0) {
    await nextTick() // warten, bis die Fehler im DOM stehen, dann erstes fehlerhaftes Feld fokussieren
    formRef.value?.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  // Leere Felder als null schicken, nicht als ''
  emit('submit', {
    jobId: props.application.jobId,
    contactId: props.application.contactId,
    status: form.status,
    appliedAt: form.appliedAt || null,
    responseAt: form.responseAt || null,
    notes: form.notes.trim() || null,
  })
}
</script>

<template>
  <form ref="formRef" class="card form" novalidate @submit.prevent="submit">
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
