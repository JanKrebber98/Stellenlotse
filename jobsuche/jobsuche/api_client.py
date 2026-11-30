"""Abruf von Ergebnisseiten aus der Jobsuche-API der Bundesagentur für Arbeit."""

from typing import Any

import requests

BASIS_URL = "https://rest.arbeitsagentur.de/jobboerse/jobsuche-service/pc/v6/jobs"
HEADERS = {"X-API-Key": "jobboerse-jobsuche"}
TIMEOUT_SEKUNDEN = 10


def hole_seite(
    was: str,
    wo: str,
    umkreis: int,
    page: int = 1,
    size: int = 50,
) -> dict[str, Any]:
    """Holt eine Ergebnisseite und gibt das rohe JSON als dict zurück.

    `params=` kodiert die Werte für die URL, Umlaute wie in "Düsseldorf"
    müssen also nicht von Hand umgewandelt werden.
    """
    antwort = requests.get(
        BASIS_URL,
        params={"was": was, "wo": wo, "umkreis": umkreis, "page": page, "size": size},
        headers=HEADERS,
        timeout=TIMEOUT_SEKUNDEN,
    )
    antwort.raise_for_status()
    return antwort.json()
