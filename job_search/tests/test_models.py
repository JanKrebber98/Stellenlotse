from collections.abc import Callable
from typing import Any

import pytest

from job_search.errors import ApiFormatError
from job_search.models import Job, job_from_json, jobs_from_response

LoadFixture = Callable[[str], dict[str, Any]]


def test_page_1_returns_all_jobs(load_fixture: LoadFixture) -> None:
    jobs = jobs_from_response(load_fixture("response_page_1.json"))

    assert len(jobs) == 5
    assert all(isinstance(job, Job) for job in jobs)


def test_first_job_has_correct_fields(load_fixture: LoadFixture) -> None:
    first = jobs_from_response(load_fixture("response_page_1.json"))[0]

    # Erwartete Werte von Hand aus response_page_1.json abgeschrieben
    assert first.reference_number == "10001-1004023579-S"
    assert first.title == "Java Entwickler (m/w/d)"
    assert first.company == "VISION Consulting GmbH"
    assert first.location == "Düsseldorf"
    assert first.url == "https://www.arbeitsagentur.de/jobsuche/jobdetail/10001-1004023579-S"


def test_empty_response_returns_empty_list(load_fixture: LoadFixture) -> None:
    assert jobs_from_response(load_fixture("response_empty.json")) == []


def test_missing_locations_gives_none() -> None:
    data: dict[str, Any] = {
        "referenznummer": "1",
        "stellenangebotsTitel": "Titel",
        "firma": "Firma",
    }

    assert job_from_json(data).location is None


def test_empty_locations_gives_none() -> None:
    data: dict[str, Any] = {
        "referenznummer": "1",
        "stellenangebotsTitel": "Titel",
        "firma": "Firma",
        "stellenlokationen": [],
    }

    assert job_from_json(data).location is None


def test_missing_required_field_raises_format_error() -> None:
    data: dict[str, Any] = {"stellenangebotsTitel": "Titel", "firma": "Firma"}

    # Die Meldung nennt das fehlende Feld, damit man weiß, was sich geändert hat
    with pytest.raises(ApiFormatError, match="referenznummer"):
        job_from_json(data)


def test_missing_title_falls_back_to_occupation() -> None:
    # Kommt in echten Antworten vor: Eine solche Stelle darf nicht den ganzen Import stoppen
    data: dict[str, Any] = {
        "referenznummer": "1",
        "firma": "Firma",
        "hauptberuf": "Frontend-Entwickler/in",
    }

    assert job_from_json(data).title == "Frontend-Entwickler/in"


def test_missing_field_in_response_raises_format_error() -> None:
    response: dict[str, Any] = {"ergebnisliste": [{"referenznummer": "1", "firma": "Firma"}]}

    with pytest.raises(ApiFormatError, match="stellenangebotsTitel"):
        jobs_from_response(response)
