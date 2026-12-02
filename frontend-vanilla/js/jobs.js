// Ansicht "Stellen": Suche mit Filtern, Liste mit Paging, Bewerbung anlegen per Klick.

import { createApplication, searchJobs } from './api.js';
import { JOBS_PAGE_SIZE } from './config.js';
import { clearState, el, showEmpty, showError, showLoading, toast } from './dom.js';
import { jobLink } from './links.js';

const form = document.getElementById('job-search');
const stateBox = document.getElementById('jobs-state');
const result = document.getElementById('jobs-result');
const paging = document.getElementById('jobs-paging');
const prevButton = document.getElementById('jobs-prev');
const nextButton = document.getElementById('jobs-next');
const pageInfo = document.getElementById('jobs-page-info');

let currentPage = 0;
// Zählt Suchanfragen. Kommt eine ältere Antwort nach einer neueren an (langsames Netz),
// wird sie verworfen, sonst würde die Liste plötzlich alte Treffer zeigen.
let requestCounter = 0;
// Wird aufgerufen, wenn eine Bewerbung angelegt wurde (main.js lädt dann die Bewerbungsliste neu)
let onApplicationCreated = () => {};

/** Aktuelle Filter aus dem Formular lesen. */
function readCriteria() {
  const data = new FormData(form);
  return {
    query: data.get('query').trim(),
    location: data.get('location').trim(),
    channelId: data.get('channelId'),
    roleCategoryId: data.get('roleCategoryId'),
    notApplied: data.get('notApplied') === 'on',
  };
}

export async function loadJobs(page = currentPage) {
  const requestId = ++requestCounter;
  showLoading(stateBox, 'Stellen werden geladen …');
  form.setAttribute('aria-busy', 'true');

  try {
    const data = await searchJobs({ ...readCriteria(), page, size: JOBS_PAGE_SIZE });
    if (requestId !== requestCounter) {
      return; // veraltete Antwort
    }
    currentPage = data.page;
    renderJobs(data);
  } catch (error) {
    if (requestId !== requestCounter) {
      return;
    }
    result.replaceChildren();
    paging.hidden = true;
    showError(stateBox, error.message, () => loadJobs(page));
  } finally {
    if (requestId === requestCounter) {
      form.removeAttribute('aria-busy');
    }
  }
}

function renderJobs({ items, page, totalItems, totalPages }) {
  if (items.length === 0) {
    result.replaceChildren();
    paging.hidden = true;
    showEmpty(stateBox, 'Keine Stellen gefunden. Filter ändern oder zurücksetzen.');
    return;
  }
  clearState(stateBox);

  const rows = items.map((job) => el('tr', {},
    el('td', {}, titleCell(job)),
    el('td', {}, job.companyName),
    el('td', {}, job.location ?? '–'),
    el('td', {}, job.channel ?? '–'),
    el('td', {}, job.roleCategory ?? '–'),
    el('td', { className: 'number' }, el('span', { className: 'badge' }, String(job.applicationCount))),
    el('td', {}, el('button', {
      type: 'button',
      className: 'small-button',
      onClick: (event) => createPlannedApplication(job, event.currentTarget),
    }, 'Bewerbung anlegen')),
  ));

  result.replaceChildren(el('div', { className: 'table-wrapper' },
    el('table', {},
      el('caption', {}, `${totalItems} Stelle(n) gefunden`),
      el('thead', {}, el('tr', {},
        el('th', { scope: 'col' }, 'Stelle'),
        el('th', { scope: 'col' }, 'Firma'),
        el('th', { scope: 'col' }, 'Ort'),
        el('th', { scope: 'col' }, 'Kanal'),
        el('th', { scope: 'col' }, 'Kategorie'),
        el('th', { scope: 'col', className: 'number' }, 'Bewerb.'),
        el('th', { scope: 'col' }, el('span', { className: 'visually-hidden' }, 'Aktion')))),
      el('tbody', {}, rows))));

  paging.hidden = totalPages <= 1;
  pageInfo.textContent = `Seite ${page + 1} von ${totalPages}`;
  prevButton.disabled = page === 0;
  nextButton.disabled = page + 1 >= totalPages;
}

/**
 * Titel mit Link zur Anzeige. Ohne gespeicherte URL (z. B. Stepstone, Indeed) gibt es
 * zusätzlich einen Such-Link. rel="noopener" schützt die eigene Seite vor der fremden.
 */
function titleCell(job) {
  const link = jobLink(job);
  const linkProps = { href: link.href, target: '_blank', rel: 'noopener noreferrer' };
  return [
    link.isSearch ? job.title : el('a', linkProps, job.title),
    link.isSearch
      ? el('div', { className: 'small' }, el('a', { ...linkProps, title: 'Websuche nach Titel, Firma und Kanal' }, 'Anzeige suchen ↗'))
      : null,
    job.referenceNumber ? el('div', { className: 'muted small' }, `Ref. ${job.referenceNumber}`) : null,
  ];
}

/** Legt eine Bewerbung mit Status "geplant" an. Der Button ist währenddessen gesperrt (kein Doppelklick). */
async function createPlannedApplication(job, button) {
  button.disabled = true;
  button.textContent = 'Wird angelegt …';
  try {
    await createApplication({ jobId: job.id, status: 'planned' });
    toast(`Bewerbung für „${job.title}“ angelegt (geplant).`);
    onApplicationCreated();
    await loadJobs(currentPage); // Anzahl der Bewerbungen aktualisieren
  } catch (error) {
    toast(`Nicht angelegt: ${error.message}`, 'error');
    button.disabled = false;
    button.textContent = 'Bewerbung anlegen';
  }
}

export function initJobs({ onCreated }) {
  onApplicationCreated = onCreated;

  form.addEventListener('submit', (event) => {
    event.preventDefault(); // sonst lädt der Browser die Seite neu
    loadJobs(0);
  });
  form.addEventListener('reset', () => {
    // Das Zurücksetzen der Felder passiert nach dem Event, deshalb kurz warten
    setTimeout(() => loadJobs(0));
  });
  // Dropdowns und Checkbox wirken sofort, Textfelder erst mit "Suchen" oder Enter
  for (const name of ['channelId', 'roleCategoryId', 'notApplied']) {
    form.elements[name].addEventListener('change', () => loadJobs(0));
  }
  prevButton.addEventListener('click', () => loadJobs(currentPage - 1));
  nextButton.addEventListener('click', () => loadJobs(currentPage + 1));
}
