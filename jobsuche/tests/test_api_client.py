from collections.abc import Callable
from typing import Any

import pytest
import requests

from jobsuche.api_client import BASIS_URL, hole_seite

LadeFixture = Callable[[str], dict[str, Any]]


class FakeAntwort:
    """Ersetzt requests.Response: liefert festes JSON, wirft keinen HTTP-Fehler."""

    def __init__(self, daten: dict[str, Any]) -> None:
        self._daten = daten

    def raise_for_status(self) -> None:
        pass

    def json(self) -> dict[str, Any]:
        return self._daten


def test_hole_seite_sendet_richtige_anfrage(
    monkeypatch: pytest.MonkeyPatch, lade_fixture: LadeFixture
) -> None:
    aufrufe: list[dict[str, Any]] = []
    fixture = lade_fixture("antwort_seite_1.json")

    def fake_get(
        url: str,
        params: dict[str, Any] | None = None,
        headers: dict[str, str] | None = None,
        timeout: float | None = None,
    ) -> FakeAntwort:
        aufrufe.append({"url": url, "params": params, "headers": headers, "timeout": timeout})
        return FakeAntwort(fixture)

    monkeypatch.setattr(requests, "get", fake_get)

    ergebnis = hole_seite("Entwickler", "Düsseldorf", 25, page=2, size=5)

    assert ergebnis == fixture
    assert len(aufrufe) == 1
    aufruf = aufrufe[0]
    assert aufruf["url"] == BASIS_URL
    assert aufruf["params"] == {
        "was": "Entwickler",
        "wo": "Düsseldorf",
        "umkreis": 25,
        "page": 2,
        "size": 5,
    }
    assert aufruf["headers"]["X-API-Key"] == "jobboerse-jobsuche"
    assert aufruf["timeout"] is not None
