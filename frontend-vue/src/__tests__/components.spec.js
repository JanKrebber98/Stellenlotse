// Komponententests: Komponente einzeln "mounten", Props hineingeben, Ausgabe und Events prüfen
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import AsyncState from '@/components/AsyncState.vue'
import JobCard from '@/components/JobCard.vue'
import PaginationNav from '@/components/PaginationNav.vue'
import StatusBadge from '@/components/StatusBadge.vue'

const job = {
  id: 7,
  title: 'Java Developer',
  companyName: 'Nordlicht Software GmbH',
  location: 'Köln',
  channel: 'LinkedIn',
  roleCategory: null,
  url: 'https://example.org/7',
  referenceNumber: '10000-1-S',
  applicationCount: 2,
}

describe('StatusBadge', () => {
  it('zeigt den deutschen Text und eine Klasse je Status', () => {
    const wrapper = mount(StatusBadge, { props: { status: 'interview' } })

    expect(wrapper.text()).toBe('Gespräch')
    expect(wrapper.classes()).toContain('status-badge--interview')
  })
})

describe('JobCard', () => {
  it('zeigt die Daten der Stelle', () => {
    const wrapper = mount(JobCard, { props: { job } })

    expect(wrapper.find('h3 a').attributes('href')).toBe('https://example.org/7')
    expect(wrapper.find('h3 a').attributes('rel')).toContain('noopener')
    expect(wrapper.text()).toContain('Nordlicht Software GmbH')
    expect(wrapper.text()).toContain('Kategorie–') // fehlender Wert als Strich
  })

  it('bietet ohne URL einen Such-Link statt eines Titel-Links', () => {
    const wrapper = mount(JobCard, { props: { job: { ...job, url: null, channel: 'Stepstone' } } })

    expect(wrapper.find('h3 a').exists()).toBe(false)
    const search = wrapper.find('a.search-link')
    expect(search.text()).toBe('Anzeige suchen ↗')
    expect(search.attributes('href')).toBe(
      'https://www.google.com/search?q=Java%20Developer%20Nordlicht%20Software%20GmbH%20Stepstone',
    )
    expect(search.attributes('rel')).toContain('noopener')
  })

  it('meldet einen Klick als Event "apply" mit der Stelle', async () => {
    const wrapper = mount(JobCard, { props: { job } })

    await wrapper.find('button').trigger('click')

    expect(wrapper.emitted('apply')).toEqual([[job]])
  })

  it('sperrt den Button, solange angelegt wird', () => {
    const wrapper = mount(JobCard, { props: { job, busy: true } })

    expect(wrapper.find('button').attributes('disabled')).toBeDefined()
    expect(wrapper.find('button').text()).toBe('Wird angelegt …')
  })

  it('gibt HTML aus den Daten als Text aus (kein XSS)', () => {
    const wrapper = mount(JobCard, { props: { job: { ...job, url: null, title: '<img src=x onerror=alert(1)>' } } })

    expect(wrapper.find('img').exists()).toBe(false)
    expect(wrapper.find('h3').text()).toBe('<img src=x onerror=alert(1)>')
  })
})

describe('AsyncState', () => {
  const slots = { default: '<p class="content">Inhalt</p>' }

  it('zeigt beim Laden den Spinner statt des Inhalts', () => {
    const wrapper = mount(AsyncState, { props: { loading: true }, slots })

    expect(wrapper.find('.spinner').exists()).toBe(true)
    expect(wrapper.find('.content').exists()).toBe(false)
  })

  it('zeigt Fehler mit "Erneut versuchen"', async () => {
    const wrapper = mount(AsyncState, { props: { error: 'API nicht erreichbar' }, slots })

    expect(wrapper.text()).toContain('API nicht erreichbar')
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('retry')).toHaveLength(1)
  })

  it('zeigt den Leertext', () => {
    const wrapper = mount(AsyncState, { props: { empty: true, emptyText: 'Keine Stellen gefunden.' }, slots })

    expect(wrapper.text()).toContain('Keine Stellen gefunden.')
    expect(wrapper.find('.content').exists()).toBe(false)
  })

  it('zeigt sonst den Inhalt', () => {
    const wrapper = mount(AsyncState, { props: {}, slots })

    expect(wrapper.find('.content').exists()).toBe(true)
  })
})

describe('PaginationNav', () => {
  it('ist bei nur einer Seite unsichtbar', () => {
    expect(mount(PaginationNav, { props: { page: 0, totalPages: 1 } }).find('nav').exists()).toBe(false)
  })

  it('sperrt "Zurück" auf Seite 1 und meldet die nächste Seite', async () => {
    const wrapper = mount(PaginationNav, { props: { page: 0, totalPages: 3 } })
    const [prev, next] = wrapper.findAll('button')

    expect(prev.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toContain('Seite 1 von 3')
    await next.trigger('click')
    expect(wrapper.emitted('change')).toEqual([[1]])
  })
})
