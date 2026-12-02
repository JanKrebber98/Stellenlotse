// Einstiegspunkt: Lookups laden, Ansichten starten, Tabs umschalten.

import { getApplicationStatuses, getChannels, getRoleCategories } from './api.js';
import { initApplications, loadApplications } from './applications.js';
import { fillSelect, showError } from './dom.js';
import { initJobs, loadJobs } from './jobs.js';

const tabs = [
  { button: document.getElementById('tab-jobs'), panel: document.getElementById('panel-jobs') },
  { button: document.getElementById('tab-applications'), panel: document.getElementById('panel-applications') },
];
let applicationsLoaded = false;
let applicationsOutdated = false;

function showTab(index) {
  tabs.forEach(({ button, panel }, i) => {
    const active = i === index;
    button.setAttribute('aria-selected', String(active));
    button.tabIndex = active ? 0 : -1;
    panel.hidden = !active;
  });
  // Bewerbungen erst laden, wenn der Tab zum ersten Mal geöffnet wird (oder sich etwas geändert hat)
  if (index === 1 && (!applicationsLoaded || applicationsOutdated)) {
    applicationsLoaded = true;
    applicationsOutdated = false;
    loadApplications();
  }
}

function initTabs() {
  tabs.forEach(({ button }, index) => {
    button.addEventListener('click', () => showTab(index));
    // Pfeiltasten zwischen Tabs (übliches Verhalten für role="tab")
    button.addEventListener('keydown', (event) => {
      if (event.key === 'ArrowRight' || event.key === 'ArrowLeft') {
        const next = (index + (event.key === 'ArrowRight' ? 1 : -1) + tabs.length) % tabs.length;
        tabs[next].button.focus();
        showTab(next);
      }
    });
  });
}

async function start() {
  initTabs();
  const jobsState = document.getElementById('jobs-state');

  // Dropdown-Werte parallel laden. Ohne sie lässt sich nichts sinnvoll anzeigen.
  let channels, categories, statuses;
  try {
    [channels, categories, statuses] = await Promise.all([
      getChannels(), getRoleCategories(), getApplicationStatuses(),
    ]);
  } catch (error) {
    showError(jobsState, error.message, () => window.location.reload());
    return;
  }

  fillSelect(document.getElementById('job-channel'), channels.map((c) => ({ value: c.id, label: c.name })));
  fillSelect(document.getElementById('job-category'), categories.map((c) => ({ value: c.id, label: c.name })));

  initApplications(statuses);
  initJobs({ onCreated: () => { applicationsOutdated = true; } });
  loadJobs(0);
}

start();
