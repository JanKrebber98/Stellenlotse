"""Abruf von Ergebnisseiten aus der Jobsuche-API der Bundesagentur für Arbeit."""

from typing import Any

import requests

from job_search.errors import ApiError, ApiFormatError
from job_search.models import Job, jobs_from_response

BASE_URL = "https://rest.arbeitsagentur.de/jobboerse/jobsuche-service/pc/v6/jobs"
HEADERS = {"X-API-Key": "jobboerse-jobsuche"}
TIMEOUT_SECONDS = 10
MAX_PAGES = 100  # Notbremse, falls die API nie eine "letzte Seite" meldet
API_DOCS = "https://github.com/bundesAPI/jobsuche-api"


def fetch_page(
    query: str,
    location: str,
    radius_km: int,
    page: int = 1,
    size: int = 50,
) -> dict[str, Any]:
    """Holt eine Ergebnisseite und gibt das rohe JSON als dict zurück.

    `params=` kodiert die Werte für die URL, Umlaute wie in "Düsseldorf"
    müssen also nicht von Hand umgewandelt werden.
    Die Parameternamen der API (was, wo, umkreis) sind deutsch und bleiben so.

    Technische Fehler von requests werden in ApiError übersetzt, damit die CLI
    eine verständliche Meldung statt eines Tracebacks zeigen kann.
    """
    try:
        response = requests.get(
            BASE_URL,
            params={"was": query, "wo": location, "umkreis": radius_km, "page": page, "size": size},
            headers=HEADERS,
            timeout=TIMEOUT_SECONDS,
        )
    # Reihenfolge wichtig: ConnectTimeout ist sowohl Timeout als auch ConnectionError
    except requests.Timeout as error:
        raise ApiError(
            f"Die Jobsuche-API hat nicht innerhalb von {TIMEOUT_SECONDS} Sekunden geantwortet. "
            "Bitte später erneut versuchen."
        ) from error
    except requests.ConnectionError as error:
        raise ApiError(
            "Die Jobsuche-API ist nicht erreichbar. Bitte die Internetverbindung prüfen."
        ) from error
    except requests.RequestException as error:
        raise ApiError(f"Die Anfrage an die Jobsuche-API ist fehlgeschlagen: {error}") from error

    try:
        response.raise_for_status()
    except requests.HTTPError as error:
        raise ApiError(_http_error_message(response.status_code)) from error

    try:
        data = response.json()
    except ValueError as error:  # requests.JSONDecodeError erbt von ValueError
        raise ApiFormatError("Die Antwort der Jobsuche-API ist kein gültiges JSON.") from error
    if not isinstance(data, dict):
        raise ApiFormatError("Die Antwort der Jobsuche-API hat ein unerwartetes Format.")
    result: dict[str, Any] = data
    return result


def _http_error_message(status_code: int) -> str:
    """Baut eine Meldung mit Hinweis, was beim jeweiligen HTTP-Status zu tun ist."""
    message = f"Die Jobsuche-API meldet HTTP-Status {status_code}."
    if status_code in (401, 403, 404):
        return (
            f"{message} Vermutlich haben sich API-Version, Adresse oder API-Key geändert, "
            f"siehe {API_DOCS}."
        )
    if status_code == 429:
        return f"{message} Zu viele Anfragen, bitte kurz warten und erneut versuchen."
    if status_code >= 500:
        return f"{message} Problem auf Seiten der Arbeitsagentur, bitte später erneut versuchen."
    return message


def fetch_all_jobs(
    query: str,
    location: str,
    radius_km: int,
    size: int = 50,
    max_pages: int = MAX_PAGES,
) -> list[Job]:
    """Holt Seite für Seite, bis alle Treffer da sind, und gibt alle Stellen zurück.

    Die Schleife endet, sobald eine der Bedingungen erfüllt ist:
    - die Seite hat weniger als `size` Stellen (letzte Seite oder leer),
    - `maxErgebnisse` ist erreicht,
    - `max_pages` ist erreicht (Schutz vor Endlosschleife).
    """
    all_jobs: list[Job] = []

    for page in range(1, max_pages + 1):
        response = fetch_page(query, location, radius_km, page=page, size=size)
        jobs = jobs_from_response(response)
        all_jobs.extend(jobs)

        total_results: int = response.get("maxErgebnisse", 0)
        if len(jobs) < size or len(all_jobs) >= total_results:
            break

    return all_jobs
