// Übernommen aus frontend-vanilla (Projekt 9): reines JavaScript, läuft ohne Änderung auch in Vue.
// Clientseitige Prüfung einer Bewerbung, gleiche Regeln wie in der API (und den CHECKs der DB).
// Die API prüft trotzdem selbst: Clientseitige Validierung ist nur Komfort, kein Schutz.

export const NOTES_MAX_LENGTH = 2000;

/**
 * @param {{status: string, appliedAt: string, responseAt: string, notes: string}} values
 *        Datumswerte als 'JJJJ-MM-TT' oder '' (so liefert sie <input type="date">)
 * @returns {Object<string, string>} Feldname -> Fehlermeldung; leeres Objekt = alles in Ordnung
 */
export function validateApplication({ status, appliedAt, responseAt, notes }) {
  const errors = {};

  if (!status) {
    errors.status = 'Bitte einen Status wählen.';
  }
  if (status && status !== 'planned' && !appliedAt) {
    errors.appliedAt = 'Ist Pflicht, außer bei Status „geplant“.';
  }
  if (responseAt) {
    if (!appliedAt) {
      errors.responseAt = 'Geht nur zusammen mit „Beworben am“.';
    } else if (responseAt < appliedAt) {
      // 'JJJJ-MM-TT' lässt sich als Text vergleichen, die Reihenfolge stimmt
      errors.responseAt = 'Darf nicht vor „Beworben am“ liegen.';
    }
  }
  if (notes && notes.length > NOTES_MAX_LENGTH) {
    errors.notes = `Höchstens ${NOTES_MAX_LENGTH} Zeichen.`;
  }
  return errors;
}

/**
 * Angaben zu Firma und Stelle, wenn man eine Bewerbung ohne gefundene Stelle anlegt.
 * @param {{companyName: string, jobTitle: string, url: string}} values
 */
export function validateJob({ companyName, jobTitle, url }) {
  const errors = {};
  if (!companyName.trim()) {
    errors.companyName = 'Bitte die Firma eintragen.';
  }
  if (!jobTitle.trim()) {
    errors.jobTitle = 'Bitte die Stelle eintragen.';
  }
  if (url.trim() && !/^https?:\/\/\S+$/.test(url.trim())) {
    errors.url = 'Muss mit http:// oder https:// beginnen und darf keine Leerzeichen enthalten.';
  }
  return errors;
}

/** Heutiges Datum als 'JJJJ-MM-TT' in lokaler Zeit (toISOString wäre UTC und nachts falsch). */
export function today(now = new Date()) {
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}
