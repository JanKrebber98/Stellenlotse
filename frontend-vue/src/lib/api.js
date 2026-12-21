// Zugriff auf die REST-API, übernommen aus frontend-vanilla. Nur die Basis-URL ist anders.

// Über den Vite-Proxy (vite.config.js): /api/... wird an die Spring-API weitergereicht
export const API_BASE_URL = '/api';

/**
 * Fehler der API in einheitlicher Form. status 0 = Server nicht erreichbar.
 * fieldErrors kommt aus dem Fehlerformat der API: [{ field, message }].
 */
export class ApiError extends Error {
  constructor(status, message, fieldErrors = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

/**
 * Baut den Query-String und lässt leere Werte weg.
 * buildQuery({ query: 'java', channelId: '', notApplied: false }) -> '?query=java'
 * URLSearchParams kodiert Sonderzeichen und Umlaute ("Köln") automatisch.
 */
export function buildQuery(params) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '' || value === false) {
      continue;
    }
    search.append(key, String(value));
  }
  const text = search.toString();
  return text ? `?${text}` : '';
}

/**
 * Zentrale fetch-Funktion: JSON hin und zurück, Fehler immer als ApiError.
 * fetch wirft nur bei Netzwerkproblemen; HTTP-Fehler (400, 404 …) muss man selbst prüfen.
 */
export async function request(path, { method = 'GET', body } = {}) {
  let response;
  try {
    response = await fetch(API_BASE_URL + path, {
      method,
      headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, `Die API ist nicht erreichbar. Läuft die API unter http://localhost:8080?`);
  }

  if (response.status === 204) {
    return null;
  }
  // Auch Fehlerantworten enthalten JSON (einheitliches Fehlerformat der API)
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiError(
      response.status,
      data?.message ?? `Unerwartete Antwort der API (HTTP ${response.status}).`,
      Array.isArray(data?.fieldErrors) ? data.fieldErrors : [],
    );
  }
  return data;
}

// ---------- Endpunkte ----------

export const getChannels = () => request('/channels');
export const getCompanies = () => request('/companies');
export const getRoleCategories = () => request('/role-categories');
export const getApplicationStatuses = () => request('/application-statuses');

export function searchJobs({ query, location, channelId, roleCategoryId, notApplied, page = 0, size }) {
  return request('/jobs' + buildQuery({ query, location, channelId, roleCategoryId, notApplied, page, size }));
}

export const getApplications = (status) => request('/applications' + buildQuery({ status }));
export const createApplication = (body) => request('/applications', { method: 'POST', body });
// Bewerbung auf eine Stelle, die noch nicht in der Datenbank steht (Firma und Stelle im Body)
export const createManualApplication = (body) => request('/applications/manual', { method: 'POST', body });
export const updateApplication = (id, body) => request(`/applications/${id}`, { method: 'PUT', body });
export const deleteApplication = (id) => request(`/applications/${id}`, { method: 'DELETE' });
export const getApplication = (id) => request(`/applications/${id}`);
