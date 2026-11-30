"""Datenmodell für Stellen aus der Jobsuche-API und Umwandlung aus dem JSON."""

from dataclasses import dataclass
from typing import Any

DETAIL_URL = "https://www.arbeitsagentur.de/jobsuche/jobdetail/{reference_number}"


@dataclass(frozen=True)
class Job:
    """Eine Stelle mit den Feldern, die in die Tabellen job und company gehen."""

    reference_number: str  # job.reference_number
    title: str  # job.title
    company: str  # company.name
    location: str | None  # job.location
    url: str  # job.url


def _location_from_json(data: dict[str, Any]) -> str | None:
    """Liest den Ort der ersten Stellenlokation. None, wenn keiner angegeben ist."""
    locations: list[dict[str, Any]] = data.get("stellenlokationen") or []
    if not locations:
        return None
    address: dict[str, Any] = locations[0].get("adresse") or {}
    city: str | None = address.get("ort")
    return city


def job_from_json(data: dict[str, Any]) -> Job:
    """Wandelt eine Stelle aus der `ergebnisliste` in ein Job-Objekt um.

    Pflichtfelder werden mit [] gelesen: Fehlt eins, gibt es einen KeyError.
    """
    reference_number = data["referenznummer"]
    return Job(
        reference_number=reference_number,
        title=data["stellenangebotsTitel"],
        company=data["firma"],
        location=_location_from_json(data),
        url=DETAIL_URL.format(reference_number=reference_number),
    )


def jobs_from_response(response: dict[str, Any]) -> list[Job]:
    """Wandelt eine komplette API-Antwort (eine Seite) in eine Liste von Stellen um.

    Bei 0 Treffern fehlt `ergebnisliste` ganz, deshalb .get() mit leerer Liste.
    """
    return [job_from_json(entry) for entry in response.get("ergebnisliste", [])]
