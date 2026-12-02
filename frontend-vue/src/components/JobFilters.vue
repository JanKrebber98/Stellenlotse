<script setup>
import { reactive, watch } from 'vue'
import { useLookupsStore } from '@/stores/lookups.js'

// Die Filter gehören der Elternkomponente (JobsView). Diese Komponente bearbeitet eine
// Kopie und meldet sie per Event "search", statt die Props direkt zu verändern.
const props = defineProps({
  filters: { type: Object, required: true },
})
const emit = defineEmits(['search'])

const lookups = useLookupsStore()
const empty = { query: '', location: '', channelId: '', roleCategoryId: '', notApplied: false }
const form = reactive({ ...empty, ...props.filters })

// Ändert sich die URL (z. B. Zurück-Taste), Formular nachziehen
watch(() => props.filters, (value) => Object.assign(form, empty, value))

function submit() {
  emit('search', { ...form, query: form.query.trim(), location: form.location.trim() })
}

function reset() {
  Object.assign(form, empty)
  submit()
}
</script>

<template>
  <form class="filters" novalidate @submit.prevent="submit" @reset.prevent="reset">
    <div class="field">
      <label for="job-query">Suchbegriff</label>
      <input id="job-query" v-model="form.query" type="search" placeholder="Titel oder Firma" maxlength="100">
    </div>
    <div class="field">
      <label for="job-location">Ort</label>
      <input id="job-location" v-model="form.location" type="search" placeholder="z. B. Köln" maxlength="100">
    </div>
    <div class="field">
      <label for="job-channel">Kanal</label>
      <!-- Dropdowns wirken sofort (@change), Textfelder erst mit "Suchen" oder Enter -->
      <select id="job-channel" v-model="form.channelId" @change="submit">
        <option value="">Alle Kanäle</option>
        <option v-for="channel in lookups.channels" :key="channel.id" :value="String(channel.id)">
          {{ channel.name }}
        </option>
      </select>
    </div>
    <div class="field">
      <label for="job-category">Kategorie</label>
      <select id="job-category" v-model="form.roleCategoryId" @change="submit">
        <option value="">Alle Kategorien</option>
        <option v-for="category in lookups.roleCategories" :key="category.id" :value="String(category.id)">
          {{ category.name }}
        </option>
      </select>
    </div>
    <div class="field field-checkbox">
      <input id="job-not-applied" v-model="form.notApplied" type="checkbox" @change="submit">
      <label for="job-not-applied">Nur noch nicht beworben</label>
    </div>
    <div class="actions">
      <button type="submit" class="primary">Suchen</button>
      <button type="reset">Zurücksetzen</button>
    </div>
  </form>
</template>
