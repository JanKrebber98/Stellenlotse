from collections.abc import Callable
from typing import Any

import pytest

from jobsuche.models import Stelle, stelle_aus_json, stellen_aus_antwort

LadeFixture = Callable[[str], dict[str, Any]]


def test_seite_1_liefert_alle_stellen(lade_fixture: LadeFixture) -> None:
    stellen = stellen_aus_antwort(lade_fixture("antwort_seite_1.json"))

    assert len(stellen) == 5
    assert all(isinstance(s, Stelle) for s in stellen)


def test_erste_stelle_hat_richtige_felder(lade_fixture: LadeFixture) -> None:
    erste = stellen_aus_antwort(lade_fixture("antwort_seite_1.json"))[0]

    # Erwartete Werte von Hand aus antwort_seite_1.json abgeschrieben
    assert erste.referenznummer == "10001-1004023579-S"
    assert erste.titel == "Java Entwickler (m/w/d)"
    assert erste.firma == "VISION Consulting GmbH"
    assert erste.ort == "Düsseldorf"
    assert erste.url == "https://www.arbeitsagentur.de/jobsuche/jobdetail/10001-1004023579-S"


def test_leere_antwort_ergibt_leere_liste(lade_fixture: LadeFixture) -> None:
    assert stellen_aus_antwort(lade_fixture("antwort_leer.json")) == []


def test_ohne_stellenlokationen_ist_ort_none() -> None:
    daten: dict[str, Any] = {
        "referenznummer": "1",
        "stellenangebotsTitel": "Titel",
        "firma": "Firma",
    }

    assert stelle_aus_json(daten).ort is None


def test_leere_stellenlokationen_ist_ort_none() -> None:
    daten: dict[str, Any] = {
        "referenznummer": "1",
        "stellenangebotsTitel": "Titel",
        "firma": "Firma",
        "stellenlokationen": [],
    }

    assert stelle_aus_json(daten).ort is None


def test_fehlendes_pflichtfeld_wirft_keyerror() -> None:
    daten: dict[str, Any] = {"stellenangebotsTitel": "Titel", "firma": "Firma"}

    with pytest.raises(KeyError):
        stelle_aus_json(daten)
