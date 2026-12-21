<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import ApplicationForm from '@/components/ApplicationForm.vue'
import { useToast } from '@/composables/useToast.js'
import { ApiError, createManualApplication, getCompanies } from '@/lib/api.js'
import { today } from '@/lib/validation.js'
import { useLookupsStore } from '@/stores/lookups.js'

const router = useRouter()
const lookups = useLookupsStore()
const { show } = useToast()

const companyNames = ref([])
const saving = ref(false)
const serverErrors = ref({})
const serverMessage = ref('')

// Meistens trägt man etwas nach, das man gerade abgeschickt hat
const application = { status: 'applied', appliedAt: today() }

onMounted(async () => {
  try {
    companyNames.value = (await getCompanies()).map((company) => company.name)
  } catch {
    // Nur Vorschläge beim Tippen: Ohne sie funktioniert das Formular genauso
  }
})

async function save(body) {
  saving.value = true
  serverErrors.value = {}
  serverMessage.value = ''
  try {
    const created = await createManualApplication(body)
    show(`Bewerbung für „${created.jobTitle}“ angelegt.`)
    router.push({ name: 'applications' })
  } catch (e) {
    if (e instanceof ApiError) {
      serverErrors.value = Object.fromEntries(e.fieldErrors.map((f) => [f.field, f.message]))
    }
    serverMessage.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <p><RouterLink :to="{ name: 'applications' }">‹ Zurück zur Liste</RouterLink></p>
  <h2>Bewerbung manuell anlegen</h2>
  <p class="muted">Für Stellen, die nicht unter „Stellen“ stehen. Firma und Stelle werden mit angelegt, falls es sie noch nicht gibt.</p>

  <ApplicationForm
    with-job
    :application="application"
    :status-options="lookups.statusOptions"
    :channels="lookups.channels"
    :company-names="companyNames"
    :server-errors="serverErrors"
    :server-message="serverMessage"
    :saving="saving"
    @submit="save"
    @cancel="router.push({ name: 'applications' })"
  />
</template>
