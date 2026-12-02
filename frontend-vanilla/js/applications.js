// Ansicht "Bewerbungen": Liste mit Statusfilter, Status direkt ändern, Bearbeiten-Dialog, Löschen.

import { ApiError, deleteApplication, getApplications, updateApplication } from './api.js';
import { clearState, el, fillSelect, showEmpty, showError, showLoading, toast } from './dom.js';
import { formatDate, statusLabel } from './labels.js';
import { today, validateApplication } from './validation.js';

const statusFilter = document.getElementById('application-status-filter');
const stateBox = document.getElementById('applications-state');
const result = document.getElementById('applications-result');

const dialog = document.getElementById('application-dialog');
const form = document.getElementById('application-form');
const dialogJob = document.getElementById('application-dialog-job');
const formError = document.getElementById('application-form-error');
const FORM_FIELDS = ['status', 'appliedAt', 'responseAt', 'notes'];

let statuses = [];
let editing = null; // Bewerbung, die gerade im Dialog bearbeitet wird

/** Aus einer Bewerbung (Antwort der API) den Request-Body für PUT bauen. */
export function toRequest(application, changes = {}) {
  return {
    jobId: application.jobId,
    contactId: application.contactId,
    appliedAt: application.appliedAt,
    status: application.status,
    responseAt: application.responseAt,
    notes: application.notes,
    ...changes,
  };
}

export async function loadApplications() {
  showLoading(stateBox, 'Bewerbungen werden geladen …');
  try {
    const applications = await getApplications(statusFilter.value);
    renderApplications(applications);
  } catch (error) {
    result.replaceChildren();
    showError(stateBox, error.message, loadApplications);
  }
}

function renderApplications(applications) {
  if (applications.length === 0) {
    result.replaceChildren();
    showEmpty(stateBox, statusFilter.value
      ? `Keine Bewerbungen mit Status „${statusLabel(statusFilter.value)}“.`
      : 'Noch keine Bewerbungen. Im Bereich „Stellen“ per Klick eine anlegen.');
    return;
  }
  clearState(stateBox);

  const rows = applications.map((application) => el('tr', {},
    el('td', {}, el('div', {}, application.jobTitle), el('div', { className: 'muted small' }, application.companyName)),
    el('td', {}, statusSelect(application)),
    el('td', {}, formatDate(application.appliedAt)),
    el('td', {}, formatDate(application.responseAt)),
    el('td', { className: 'notes' }, application.notes ?? ''),
    el('td', { className: 'row-actions' },
      el('button', { type: 'button', className: 'small-button', onClick: () => openDialog(application) }, 'Bearbeiten'),
      el('button', { type: 'button', className: 'small-button danger', onClick: () => remove(application) }, 'Löschen')),
  ));

  result.replaceChildren(el('div', { className: 'table-wrapper' },
    el('table', {},
      el('caption', {}, `${applications.length} Bewerbung(en)`),
      el('thead', {}, el('tr', {},
        el('th', { scope: 'col' }, 'Stelle / Firma'),
        el('th', { scope: 'col' }, 'Status'),
        el('th', { scope: 'col' }, 'Beworben am'),
        el('th', { scope: 'col' }, 'Antwort am'),
        el('th', { scope: 'col' }, 'Notizen'),
        el('th', { scope: 'col' }, el('span', { className: 'visually-hidden' }, 'Aktionen')))),
      el('tbody', {}, rows))));
}

/** Status direkt in der Liste ändern. Fehlt dafür das Bewerbungsdatum, öffnet sich das Formular. */
function statusSelect(application) {
  const select = el('select', { ariaLabel: `Status von ${application.jobTitle}` });
  fillSelect(select, statuses.map((s) => ({ value: s, label: statusLabel(s) })), { keepFirst: false });
  select.value = application.status;

  select.addEventListener('change', async () => {
    const changed = toRequest(application, { status: select.value });
    const errors = validateApplication(changed);
    if (Object.keys(errors).length > 0) {
      select.value = application.status; // erst übernehmen, wenn das Formular gespeichert ist
      openDialog(application, { status: changed.status, appliedAt: today() }, 'Für diesen Status fehlt das Bewerbungsdatum. Bitte prüfen und speichern.');
      return;
    }
    select.disabled = true;
    try {
      await updateApplication(application.id, changed);
      toast(`Status geändert: ${statusLabel(changed.status)}`);
      await loadApplications();
    } catch (error) {
      select.value = application.status;
      select.disabled = false;
      toast(`Nicht gespeichert: ${error.message}`, 'error');
    }
  });
  return select;
}

async function remove(application) {
  // confirm() blockiert, ist aber für eine Sicherheitsabfrage ohne Framework ausreichend
  if (!window.confirm(`Bewerbung „${application.jobTitle}“ bei ${application.companyName} wirklich löschen?`)) {
    return;
  }
  try {
    await deleteApplication(application.id);
    toast('Bewerbung gelöscht.');
    await loadApplications();
  } catch (error) {
    toast(`Nicht gelöscht: ${error.message}`, 'error');
  }
}

// ---------- Dialog zum Bearbeiten ----------

function openDialog(application, presets = {}, hint = '') {
  editing = application;
  dialogJob.textContent = `${application.jobTitle} – ${application.companyName}`;
  const values = { ...toRequest(application), ...presets };
  form.elements.status.value = values.status;
  form.elements.appliedAt.value = values.appliedAt ?? '';
  form.elements.responseAt.value = values.responseAt ?? '';
  form.elements.notes.value = values.notes ?? '';
  showFieldErrors({});
  formError.textContent = hint;
  dialog.showModal();
}

function readForm() {
  return {
    status: form.elements.status.value,
    appliedAt: form.elements.appliedAt.value,
    responseAt: form.elements.responseAt.value,
    notes: form.elements.notes.value.trim(),
  };
}

/** Fehler unter die Felder schreiben und die Felder als ungültig markieren (für Screenreader). */
function showFieldErrors(errors) {
  for (const field of FORM_FIELDS) {
    const message = errors[field] ?? '';
    document.getElementById(`error-${field}`).textContent = message;
    form.elements[field].setAttribute('aria-invalid', message ? 'true' : 'false');
  }
}

async function submitDialog(event) {
  event.preventDefault();
  const values = readForm();

  // 1. Clientseitig prüfen: schnelle Rückmeldung ohne Anfrage
  const errors = validateApplication(values);
  showFieldErrors(errors);
  formError.textContent = '';
  if (Object.keys(errors).length > 0) {
    form.querySelector('[aria-invalid="true"]')?.focus();
    return;
  }

  // 2. Speichern. Leere Felder als null schicken, nicht als ''.
  const body = toRequest(editing, {
    status: values.status,
    appliedAt: values.appliedAt || null,
    responseAt: values.responseAt || null,
    notes: values.notes || null,
  });
  const submitButton = form.querySelector('button[type="submit"]');
  submitButton.disabled = true;
  try {
    await updateApplication(editing.id, body);
    dialog.close();
    toast('Bewerbung gespeichert.');
    await loadApplications();
  } catch (error) {
    // 3. Serverseitige Fehler anzeigen: Feldfehler unter die Felder, Rest oben
    if (error instanceof ApiError && error.fieldErrors.length > 0) {
      showFieldErrors(Object.fromEntries(error.fieldErrors.map((f) => [f.field, f.message])));
    }
    formError.textContent = error.message;
  } finally {
    submitButton.disabled = false;
  }
}

export function initApplications(statusValues) {
  statuses = statusValues;
  const options = statuses.map((s) => ({ value: s, label: statusLabel(s) }));
  fillSelect(statusFilter, options);
  fillSelect(form.elements.status, options, { keepFirst: false });

  statusFilter.addEventListener('change', loadApplications);
  form.addEventListener('submit', submitDialog);
  document.getElementById('application-form-cancel').addEventListener('click', () => dialog.close());
}
