// Kurze Rückmeldungen ("Bewerbung angelegt"). Der Zustand liegt außerhalb der Funktion,
// deshalb sehen alle Komponenten dieselbe Meldung (ein kleiner, geteilter State ohne Pinia).

import { reactive } from 'vue'

const state = reactive({ message: '', kind: 'success', visible: false })
let timer

export function useToast() {
  function show(message, kind = 'success') {
    state.message = message
    state.kind = kind
    state.visible = true
    clearTimeout(timer)
    timer = setTimeout(() => {
      state.visible = false
    }, 3000)
  }

  return { toast: state, show }
}
