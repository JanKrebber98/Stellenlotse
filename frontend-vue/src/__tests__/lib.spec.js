// Tests der übernommenen reinen JavaScript-Module (wie in frontend-vanilla, hier mit Vitest)
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, buildQuery, request, searchJobs } from '@/lib/api.js'
import { formatDate, statusLabel } from '@/lib/labels.js'
import { validateApplication } from '@/lib/validation.js'

afterEach(() => vi.unstubAllGlobals())

describe('validateApplication', () => {
  it('erlaubt geplant ohne Datum', () => {
    expect(validateApplication({ status: 'planned', appliedAt: '', responseAt: '', notes: '' })).toEqual({})
  })

  it('verlangt Datum bei beworben', () => {
    expect(Object.keys(validateApplication({ status: 'applied', appliedAt: '', responseAt: '', notes: '' })))
      .toEqual(['appliedAt'])
  })

  it('lehnt Antwort vor Bewerbung ab', () => {
    const errors = validateApplication({ status: 'rejected', appliedAt: '2026-11-10', responseAt: '2026-11-01', notes: '' })
    expect(errors.responseAt).toBeDefined()
  })
})

describe('api', () => {
  it('nutzt den Proxy-Pfad /api', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ items: [] }), { status: 200 }))
    vi.stubGlobal('fetch', fetchMock)

    await searchJobs({ query: 'java', location: 'Köln', page: 0, size: 20 })

    expect(fetchMock).toHaveBeenCalledWith('/api/jobs?query=java&location=K%C3%B6ln&page=0&size=20', expect.anything())
  })

  it('macht aus Fehlerantworten einen ApiError mit Feldfehlern', async () => {
    const body = { message: 'Die Anfrage ist ungültig.', fieldErrors: [{ field: 'appliedAt', message: 'ist Pflicht' }] }
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(body), { status: 400 })))

    const error = await request('/applications').catch((e) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.fieldErrors).toEqual(body.fieldErrors)
  })

  it('meldet Netzwerkfehler mit Status 0', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(request('/jobs')).rejects.toMatchObject({ status: 0 })
  })

  it('buildQuery lässt leere Werte weg', () => {
    expect(buildQuery({ status: '', notApplied: false })).toBe('')
  })
})

describe('labels', () => {
  it('übersetzt Status und Datum', () => {
    expect(statusLabel('offer')).toBe('Angebot')
    expect(formatDate('2026-12-02')).toBe('02.12.2026')
  })
})
