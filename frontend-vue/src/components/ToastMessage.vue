<script setup>
import { useToast } from '@/composables/useToast.js'

const { toast } = useToast()
</script>

<template>
  <div class="toast" :class="[toast.kind, { visible: toast.visible }]" role="status" aria-live="polite">
    {{ toast.message }}
  </div>
</template>
