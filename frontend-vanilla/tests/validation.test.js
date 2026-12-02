// Tests mit dem eingebauten Test-Runner von Node (node --test), ohne Zusatzpakete.
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { NOTES_MAX_LENGTH, today, validateApplication } from '../js/validation.js';

const valid = { status: 'applied', appliedAt: '2026-11-02', responseAt: '', notes: '' };

test('gültige Bewerbung hat keine Fehler', () => {
  assert.deepEqual(validateApplication(valid), {});
});

test('geplant ohne Datum ist erlaubt', () => {
  assert.deepEqual(validateApplication({ ...valid, status: 'planned', appliedAt: '' }), {});
});

test('beworben ohne Datum ist ein Fehler am Feld appliedAt', () => {
  assert.deepEqual(Object.keys(validateApplication({ ...valid, appliedAt: '' })), ['appliedAt']);
});

test('Datumswerte null (aus der API) werden wie leer behandelt', () => {
  assert.deepEqual(validateApplication({ status: 'planned', appliedAt: null, responseAt: null, notes: null }), {});
});

test('Antwort vor Bewerbung ist ein Fehler', () => {
  const errors = validateApplication({ ...valid, status: 'rejected', responseAt: '2026-11-01' });
  assert.deepEqual(Object.keys(errors), ['responseAt']);
});

test('Antwort am selben Tag ist erlaubt', () => {
  assert.deepEqual(validateApplication({ ...valid, status: 'rejected', responseAt: '2026-11-02' }), {});
});

test('Antwort ohne Bewerbungsdatum ist ein Fehler', () => {
  const errors = validateApplication({ status: 'planned', appliedAt: '', responseAt: '2026-11-01', notes: '' });
  assert.deepEqual(Object.keys(errors), ['responseAt']);
});

test('fehlender Status und zu lange Notizen', () => {
  const errors = validateApplication({ status: '', appliedAt: '', responseAt: '', notes: 'x'.repeat(NOTES_MAX_LENGTH + 1) });
  assert.deepEqual(Object.keys(errors).sort(), ['notes', 'status']);
});

test('today() nutzt lokale Zeit und zweistellige Monate/Tage', () => {
  assert.equal(today(new Date(2026, 0, 5, 23, 30)), '2026-01-05');
});
