"""Datenmodell für Stellen aus der Jobsuche-API und Umwandlung aus dem JSON."""

from dataclasses import dataclass
from typing import Any

DETAIL_URL = "https://www.arbeitsagentur.de/jobsuche/jobdetail/{referenznummer}"


@dataclass(frozen=True)
class Stelle:
    """Eine Stelle mit den Feldern, die in die Tabellen job und company gehen."""

    referenznummer: str  # job.reference_number
    titel: str  # job.title
    firma: str  # company.name
    ort: str | None  # job.location
    url: str  # job.url


def _ort_aus_json(daten: dict[str, Any]) -> str | None:
    """Liest den Ort der ersten Stellenlokation. None, wenn keiner angegeben ist."""
    lokationen: list[dict[str, Any]] = daten.get("stellenlokationen") or []
    if not lokationen:
        return None
    adresse: dict[str, Any] = lokationen[0].get("adresse") or {}
    ort: str | None = adresse.get("ort")
    return ort


def stelle_aus_json(daten: dict[str, Any]) -> Stelle:
    """Wandelt eine Stelle aus der `ergebnisliste` in ein Stelle-Objekt um.

    Pflichtfelder werden mit [] gelesen: Fehlt eins, gibt es einen KeyError.
    """
    referenznummer = daten["referenznummer"]
    return Stelle(
        referenznummer=referenznummer,
        titel=daten["stellenangebotsTitel"],
        firma=daten["firma"],
        ort=_ort_aus_json(daten),
        url=DETAIL_URL.format(referenznummer=referenznummer),
    )


def stellen_aus_antwort(antwort: dict[str, Any]) -> list[Stelle]:
    """Wandelt eine komplette API-Antwort (eine Seite) in eine Liste von Stellen um.

    Bei 0 Treffern fehlt `ergebnisliste` ganz, deshalb .get() mit leerer Liste.
    """
    return [stelle_aus_json(eintrag) for eintrag in antwort.get("ergebnisliste", [])]
