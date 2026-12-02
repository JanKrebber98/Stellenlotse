// Übernommen aus frontend-vanilla (wie api.js und validation.js).
// Link zur Stellenanzeige. Kein DOM in dieser Datei: testbar mit node --test.
//
// Nur Stellen aus job_search (Arbeitsagentur) haben eine gespeicherte URL. Für alle anderen
// (Stepstone, Indeed, LinkedIn …) gibt es eine Websuche nach Titel, Firma und Kanal als Ersatz.

const SEARCH_URL = 'https://www.google.com/search?q=';

/**
 * @param {{url?: string|null, title: string, companyName: string, channel?: string|null}} job
 * @returns {{href: string, isSearch: boolean}}
 */
export function jobLink(job) {
  if (job.url) {
    return { href: job.url, isSearch: false };
  }
  const terms = [job.title, job.companyName, job.channel].filter(Boolean).join(' ');
  // encodeURIComponent: Leerzeichen, Umlaute, & und # sicher in die URL
  return { href: SEARCH_URL + encodeURIComponent(terms), isSearch: true };
}
