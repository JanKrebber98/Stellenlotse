"""Abruf von Ergebnisseiten aus der Jobsuche-API der Bundesagentur für Arbeit."""

from typing import Any

import requests

from job_search.models import Job, jobs_from_response

BASE_URL = "https://rest.arbeitsagentur.de/jobboerse/jobsuche-service/pc/v6/jobs"
HEADERS = {"X-API-Key": "jobboerse-jobsuche"}
TIMEOUT_SECONDS = 10
MAX_PAGES = 100  # Notbremse, falls die API nie eine "letzte Seite" meldet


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
    """
    response = requests.get(
        BASE_URL,
        params={"was": query, "wo": location, "umkreis": radius_km, "page": page, "size": size},
        headers=HEADERS,
        timeout=TIMEOUT_SECONDS,
    )
    response.raise_for_status()
    return response.json()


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
