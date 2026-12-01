from collections.abc import Callable
from typing import Any

import pytest
import requests

from job_search.api_client import BASE_URL, fetch_all_jobs, fetch_page
from job_search.errors import ApiError, ApiFormatError

LoadFixture = Callable[[str], dict[str, Any]]


class FakeResponse:
    """Ersetzt requests.Response: liefert festes JSON, wirft keinen HTTP-Fehler."""

    def __init__(self, data: dict[str, Any]) -> None:
        self._data = data

    def raise_for_status(self) -> None:
        pass

    def json(self) -> dict[str, Any]:
        return self._data


def test_fetch_page_sends_correct_request(
    monkeypatch: pytest.MonkeyPatch, load_fixture: LoadFixture
) -> None:
    calls: list[dict[str, Any]] = []
    fixture = load_fixture("response_page_1.json")

    def fake_get(
        url: str,
        params: dict[str, Any] | None = None,
        headers: dict[str, str] | None = None,
        timeout: float | None = None,
    ) -> FakeResponse:
        calls.append({"url": url, "params": params, "headers": headers, "timeout": timeout})
        return FakeResponse(fixture)

    monkeypatch.setattr(requests, "get", fake_get)

    result = fetch_page("Entwickler", "Düsseldorf", 25, page=2, size=5)

    assert result == fixture
    assert len(calls) == 1
    call = calls[0]
    assert call["url"] == BASE_URL
    # Die Parameternamen sind von der API vorgegeben und deshalb deutsch
    assert call["params"] == {
        "was": "Entwickler",
        "wo": "Düsseldorf",
        "umkreis": 25,
        "page": 2,
        "size": 5,
    }
    assert call["headers"]["X-API-Key"] == "jobboerse-jobsuche"
    assert call["timeout"] is not None


class FakeFetchPage:
    """Ersetzt fetch_page: liefert pro Seitennummer eine vorbereitete Antwort und merkt sich die Aufrufe."""

    def __init__(self, pages: dict[int, dict[str, Any]], empty: dict[str, Any]) -> None:
        self.pages = pages
        self.empty = empty
        self.requested_pages: list[int] = []

    def __call__(
        self, query: str, location: str, radius_km: int, page: int = 1, size: int = 50
    ) -> dict[str, Any]:
        self.requested_pages.append(page)
        return self.pages.get(page, self.empty)


def test_fetch_all_jobs_walks_all_pages(
    monkeypatch: pytest.MonkeyPatch, load_fixture: LoadFixture
) -> None:
    fake = FakeFetchPage(
        pages={
            1: load_fixture("response_page_1.json"),
            2: load_fixture("response_page_2.json"),
        },
        empty=load_fixture("response_empty.json"),
    )
    monkeypatch.setattr("job_search.api_client.fetch_page", fake)

    # Die Fixtures wurden mit size=5 gespeichert
    jobs = fetch_all_jobs("Entwickler", "Düsseldorf", 25, size=5)

    assert len(jobs) == 10
    # Seite 3 ist leer -> danach Schluss, obwohl maxErgebnisse 109 sagt
    assert fake.requested_pages == [1, 2, 3]


def test_fetch_all_jobs_without_results(
    monkeypatch: pytest.MonkeyPatch, load_fixture: LoadFixture
) -> None:
    fake = FakeFetchPage(pages={}, empty=load_fixture("response_empty.json"))
    monkeypatch.setattr("job_search.api_client.fetch_page", fake)

    assert fetch_all_jobs("xyz", "Düsseldorf", 25, size=5) == []
    assert fake.requested_pages == [1]


def test_fetch_all_jobs_stops_at_total_results(
    monkeypatch: pytest.MonkeyPatch, load_fixture: LoadFixture
) -> None:
    page_1 = load_fixture("response_page_1.json")
    page_1["maxErgebnisse"] = 5  # genau eine volle Seite
    fake = FakeFetchPage(pages={1: page_1}, empty=load_fixture("response_empty.json"))
    monkeypatch.setattr("job_search.api_client.fetch_page", fake)

    jobs = fetch_all_jobs("Entwickler", "Düsseldorf", 25, size=5)

    assert len(jobs) == 5
    assert fake.requested_pages == [1]


def test_fetch_all_jobs_stops_at_max_pages(
    monkeypatch: pytest.MonkeyPatch, load_fixture: LoadFixture
) -> None:
    # Jede Seite ist voll und maxErgebnisse riesig -> nur max_pages bremst
    full_page = load_fixture("response_page_1.json")
    fake = FakeFetchPage(pages={}, empty=full_page)
    monkeypatch.setattr("job_search.api_client.fetch_page", fake)

    jobs = fetch_all_jobs("Entwickler", "Düsseldorf", 25, size=5, max_pages=3)

    assert len(jobs) == 15
    assert fake.requested_pages == [1, 2, 3]


# ---------- Fehlerfälle von fetch_page ----------


class FakeErrorResponse:
    """Antwort mit frei wählbarem Status und Inhalt, um Fehler der API nachzustellen."""

    def __init__(self, status_code: int = 200, body: Any = None, invalid_json: bool = False) -> None:
        self.status_code = status_code
        self._body = body
        self._invalid_json = invalid_json

    def raise_for_status(self) -> None:
        if self.status_code >= 400:
            raise requests.HTTPError(f"{self.status_code} Error")

    def json(self) -> Any:
        if self._invalid_json:
            raise requests.JSONDecodeError("Expecting value", "<html>", 0)
        return self._body


def patch_get(monkeypatch: pytest.MonkeyPatch, result: Exception | FakeErrorResponse) -> None:
    """Ersetzt requests.get: wirft die Exception oder liefert die vorbereitete Antwort."""

    def fake_get(*args: Any, **kwargs: Any) -> FakeErrorResponse:
        if isinstance(result, Exception):
            raise result
        return result

    monkeypatch.setattr(requests, "get", fake_get)


def test_fetch_page_timeout(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, requests.Timeout())

    with pytest.raises(ApiError, match="nicht innerhalb von 10 Sekunden"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_connect_timeout_counts_as_timeout(monkeypatch: pytest.MonkeyPatch) -> None:
    # ConnectTimeout ist Timeout UND ConnectionError: muss als Timeout gemeldet werden
    patch_get(monkeypatch, requests.ConnectTimeout())

    with pytest.raises(ApiError, match="nicht innerhalb von 10 Sekunden"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_no_connection(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, requests.ConnectionError())

    with pytest.raises(ApiError, match="Internetverbindung"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_http_403_hints_at_api_change(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, FakeErrorResponse(status_code=403))

    with pytest.raises(ApiError, match="HTTP-Status 403.*API-Version"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_server_error(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, FakeErrorResponse(status_code=503))

    with pytest.raises(ApiError, match="HTTP-Status 503.*später erneut"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_invalid_json(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, FakeErrorResponse(invalid_json=True))

    with pytest.raises(ApiFormatError, match="kein gültiges JSON"):
        fetch_page("Java", "Köln", 25)


def test_fetch_page_json_is_not_an_object(monkeypatch: pytest.MonkeyPatch) -> None:
    patch_get(monkeypatch, FakeErrorResponse(body=["keine", "Antwort"]))

    with pytest.raises(ApiFormatError, match="unerwartetes Format"):
        fetch_page("Java", "Köln", 25)
