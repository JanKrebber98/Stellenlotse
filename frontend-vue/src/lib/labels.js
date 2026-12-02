// Übernommen aus frontend-vanilla (Projekt 9): reines JavaScript, läuft ohne Änderung auch in Vue.
// Anzeige-Texte für Werte der API

export const STATUS_LABELS = {
  planned: 'geplant',
  applied: 'beworben',
  interview: 'Gespräch',
  rejected: 'Absage',
  offer: 'Angebot',
};

export function statusLabel(status) {
  return STATUS_LABELS[status] ?? status;
}

/** '2026-11-30' -> '30.11.2026'; leer -> '–' */
export function formatDate(isoDate) {
  if (!isoDate) {
    return '–';
  }
  const [year, month, day] = isoDate.slice(0, 10).split('-');
  return `${day}.${month}.${year}`;
}
