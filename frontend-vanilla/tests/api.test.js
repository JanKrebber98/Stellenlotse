import assert from 'node:assert/strict';
import { afterEach, test } from 'node:test';
import { ApiError, buildQuery, createApplication, request, searchJobs } from '../js/api.js';
import { API_BASE_URL } from '../js/config.js';
import { formatDate, statusLabel } from '../js/labels.js';

// fetch wird in jedem Test durch eine Fälschung ersetzt und danach wiederhergestellt
const realFetch = globalThis.fetch;
afterEach(() => { globalThis.fetch = realFetch; });

/** Ersetzt fetch: merkt sich den Aufruf und liefert eine Antwort mit Status und JSON. */
function fakeFetch(status, json) {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    calls.push({ url, options });
    return new Response(json === undefined ? null : JSON.stringify(json), { status });
  };
  return calls;
}

test('buildQuery lässt leere Werte weg und kodiert Umlaute', () => {
  assert.equal(buildQuery({ query: 'java dev', location: 'Köln', channelId: '', notApplied: false, page: 0 }),
    '?query=java+dev&location=K%C3%B6ln&page=0');
  assert.equal(buildQuery({ status: '' }), '');
});

test('searchJobs ruft /jobs mit Filtern und Paging auf', async () => {
  const calls = fakeFetch(200, { items: [], page: 1, size: 5, totalItems: 0, totalPages: 0 });
  await searchJobs({ query: 'java', notApplied: true, page: 1, size: 5 });
  assert.equal(calls[0].url, `${API_BASE_URL}/jobs?query=java&notApplied=true&page=1&size=5`);
});

test('POST schickt JSON mit Content-Type', async () => {
  const calls = fakeFetch(201, { id: 17 });
  const created = await createApplication({ jobId: 7, status: 'planned' });
  assert.equal(created.id, 17);
  assert.equal(calls[0].options.method, 'POST');
  assert.equal(calls[0].options.headers['Content-Type'], 'application/json');
  assert.deepEqual(JSON.parse(calls[0].options.body), { jobId: 7, status: 'planned' });
});

test('Fehlerantwort wird zu ApiError mit Meldung und Feldfehlern', async () => {
  fakeFetch(400, { status: 400, message: 'Die Anfrage ist ungültig.', fieldErrors: [{ field: 'appliedAt', message: 'ist Pflicht' }] });
  await assert.rejects(request('/applications', { method: 'POST', body: {} }), (error) => {
    assert.ok(error instanceof ApiError);
    assert.equal(error.status, 400);
    assert.equal(error.message, 'Die Anfrage ist ungültig.');
    assert.deepEqual(error.fieldErrors, [{ field: 'appliedAt', message: 'ist Pflicht' }]);
    return true;
  });
});

test('Fehler ohne JSON-Body bekommt eine allgemeine Meldung', async () => {
  globalThis.fetch = async () => new Response('Bad Gateway', { status: 502 });
  await assert.rejects(request('/jobs'), { status: 502, message: 'Unerwartete Antwort der API (HTTP 502).' });
});

test('Netzwerkfehler wird zu ApiError mit Status 0', async () => {
  globalThis.fetch = async () => { throw new TypeError('Failed to fetch'); };
  await assert.rejects(request('/jobs'), (error) => error instanceof ApiError && error.status === 0 && error.message.includes('nicht erreichbar'));
});

test('204 No Content liefert null', async () => {
  fakeFetch(204);
  assert.equal(await request('/applications/1', { method: 'DELETE' }), null);
});

test('Anzeige-Texte', () => {
  assert.equal(statusLabel('interview'), 'Gespräch');
  assert.equal(statusLabel('unbekannt'), 'unbekannt');
  assert.equal(formatDate('2026-11-30'), '30.11.2026');
  assert.equal(formatDate(null), '–');
});
