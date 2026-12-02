import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import ApplicationForm from '@/components/ApplicationForm.vue'

const statusOptions = ['planned', 'applied', 'interview', 'rejected', 'offer'].map((value) => ({ value, label: value }))

const application = {
  id: 3,
  jobId: 11,
  contactId: null,
  status: 'planned',
  appliedAt: null,
  responseAt: null,
  notes: null,
}

function mountForm(props = {}) {
  return mount(ApplicationForm, { props: { application, statusOptions, ...props }, attachTo: document.body })
}

describe('ApplicationForm', () => {
  it('zeigt Fehler erst nach dem Speichern-Versuch und schickt nichts ab', async () => {
    const wrapper = mountForm()
    await wrapper.find('#form-status').setValue('applied')

    expect(wrapper.find('#error-appliedAt').text()).toBe('') // noch kein Versuch

    await wrapper.find('form').trigger('submit')

    expect(wrapper.find('#error-appliedAt').text()).toContain('Pflicht')
    expect(wrapper.find('#form-applied-at').attributes('aria-invalid')).toBe('true')
    expect(wrapper.emitted('submit')).toBeUndefined()
    wrapper.unmount()
  })

  it('verschwindet live, sobald der Fehler behoben ist', async () => {
    const wrapper = mountForm()
    await wrapper.find('#form-status').setValue('applied')
    await wrapper.find('form').trigger('submit')

    await wrapper.find('#form-applied-at').setValue('2026-12-01')

    expect(wrapper.find('#error-appliedAt').text()).toBe('')
    wrapper.unmount()
  })

  it('schickt gültige Werte mit null statt leerer Felder', async () => {
    const wrapper = mountForm()
    await wrapper.find('#form-status').setValue('applied')
    await wrapper.find('#form-applied-at').setValue('2026-12-01')
    await wrapper.find('#form-notes').setValue('  Anschreiben angepasst  ')

    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toEqual([[{
      jobId: 11,
      contactId: null,
      status: 'applied',
      appliedAt: '2026-12-01',
      responseAt: null,
      notes: 'Anschreiben angepasst',
    }]])
    wrapper.unmount()
  })

  it('übernimmt Vorbelegungen (z. B. vom Statuswechsel in der Liste)', () => {
    const wrapper = mountForm({ presets: { status: 'applied', appliedAt: '2026-12-02' } })

    expect(wrapper.find('#form-status').element.value).toBe('applied')
    expect(wrapper.find('#form-applied-at').element.value).toBe('2026-12-02')
    wrapper.unmount()
  })

  it('zeigt Feldfehler und Meldung vom Server', () => {
    const wrapper = mountForm({
      serverErrors: { responseAt: 'darf nicht vor appliedAt liegen' },
      serverMessage: 'Die Anfrage ist ungültig.',
    })

    expect(wrapper.find('#error-responseAt').text()).toBe('darf nicht vor appliedAt liegen')
    expect(wrapper.find('[role="alert"]').text()).toBe('Die Anfrage ist ungültig.')
    wrapper.unmount()
  })
})
