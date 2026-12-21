from collections.abc import Iterable
from pathlib import Path
from typing import Any, Self

import pytest

from job_search import cli
from job_search.errors import ApiError, DatabaseError
from job_search.models import Job

JOBS = [
    Job("REF-1", "Java Entwickler", "Firma A", "Köln", "https://example.org/REF-1"),
    Job("REF-2", "Python Entwickler", "Firma B", None, "https://example.org/REF-2"),
]


class Recorder:
    """Merkt sich, ob und womit die ersetzten Funktionen aufgerufen wurden."""

    def __init__(self) -> None:
        self.fetch_args: tuple[str, str, int] | None = None
        self.connected = False
        self.saved: list[Job] | None = None


@pytest.fixture
def recorder(monkeypatch: pytest.MonkeyPatch) -> Recorder:
    """Ersetzt API und Datenbank, damit die Tests ohne Internet und ohne DB laufen."""
    rec = Recorder()

    def fake_fetch_all_jobs(query: str, location: str, radius_km: int) -> list[Job]:
        rec.fetch_args = (query, location, radius_km)
        return JOBS

    class FakeConnection:
        def __enter__(self) -> Self:
            return self

        def __exit__(self, *exc: object) -> None:
            pass

    def fake_connect() -> FakeConnection:
        rec.connected = True
        return FakeConnection()

    def fake_save_jobs(conn: Any, jobs: Iterable[Job]) -> tuple[int, int]:
        rec.saved = list(jobs)
        return 1, 1

    # In cli ersetzen, nicht im Ursprungsmodul: cli hat die Namen per "from ... import" übernommen
    monkeypatch.setattr(cli, "fetch_all_jobs", fake_fetch_all_jobs)
    monkeypatch.setattr(cli, "connect", fake_connect)
    monkeypatch.setattr(cli, "save_jobs", fake_save_jobs)
    return rec


def test_parser_uses_default_radius() -> None:
    args = cli.build_parser().parse_args(["Java", "--location", "Köln"])

    assert args.query == "Java"
    assert args.location == "Köln"
    assert args.radius == 100
    assert args.dry_run is False


def test_parser_requires_location() -> None:
    # argparse beendet das Programm bei fehlenden Pflichtargumenten mit Code 2
    with pytest.raises(SystemExit) as exit_info:
        cli.build_parser().parse_args(["Java"])

    assert exit_info.value.code == 2


def test_main_passes_arguments_to_api(recorder: Recorder) -> None:
    cli.main(["Java Entwickler", "--location", "Düsseldorf", "--radius", "10"])

    assert recorder.fetch_args == ("Java Entwickler", "Düsseldorf", 10)


def test_main_saves_jobs_and_reports(
    recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    exit_code = cli.main(["Java", "--location", "Köln"])

    assert exit_code == 0
    assert recorder.connected is True
    assert recorder.saved == JOBS
    assert "2 Stellen gefunden: 1 neu gespeichert, 1 schon vorhanden." in capsys.readouterr().out


def test_dry_run_does_not_touch_database(
    recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    exit_code = cli.main(["Java", "--location", "Köln", "--dry-run"])

    output = capsys.readouterr().out
    assert exit_code == 0
    assert recorder.connected is False
    assert recorder.saved is None
    assert "REF-1  Java Entwickler | Firma A | Köln" in output
    assert "REF-2  Python Entwickler | Firma B | -" in output  # fehlender Ort wird als "-" gezeigt
    assert "nichts gespeichert" in output


# ---------- Fehlerfälle ----------


def test_api_error_gives_message_and_exit_code_1(
    monkeypatch: pytest.MonkeyPatch, recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    def failing_fetch(query: str, location: str, radius_km: int) -> list[Job]:
        raise ApiError("Die Jobsuche-API ist nicht erreichbar.")

    monkeypatch.setattr(cli, "fetch_all_jobs", failing_fetch)

    exit_code = cli.main(["Java", "--location", "Köln"])

    captured = capsys.readouterr()
    assert exit_code == 1
    assert captured.err == "Fehler: Die Jobsuche-API ist nicht erreichbar.\n"
    assert captured.out == ""
    assert recorder.connected is False  # ohne Stellen wird die DB gar nicht erst geöffnet


def test_database_error_gives_message_and_exit_code_1(
    monkeypatch: pytest.MonkeyPatch, recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    def failing_connect() -> None:
        raise DatabaseError("Keine Verbindung zur Datenbank.")

    monkeypatch.setattr(cli, "connect", failing_connect)

    exit_code = cli.main(["Java", "--location", "Köln"])

    assert exit_code == 1
    assert "Fehler: Keine Verbindung zur Datenbank." in capsys.readouterr().err


def test_no_results_reports_and_skips_database(
    monkeypatch: pytest.MonkeyPatch, recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    def no_jobs(query: str, location: str, radius_km: int) -> list[Job]:
        return []

    monkeypatch.setattr(cli, "fetch_all_jobs", no_jobs)

    exit_code = cli.main(["xyz", "--location", "Köln", "--radius", "5"])

    assert exit_code == 0
    assert recorder.connected is False
    assert "Keine Stellen gefunden für 'xyz' in Köln (Umkreis 5 km)." in capsys.readouterr().out


def test_programming_errors_are_not_hidden(
    monkeypatch: pytest.MonkeyPatch, recorder: Recorder
) -> None:
    # Unerwartete Fehler sollen weiter mit Traceback auffallen, nicht verschluckt werden
    def buggy_fetch(query: str, location: str, radius_km: int) -> list[Job]:
        raise ZeroDivisionError

    monkeypatch.setattr(cli, "fetch_all_jobs", buggy_fetch)

    with pytest.raises(ZeroDivisionError):
        cli.main(["Java", "--location", "Köln"])


# ---------- CSV-Export ----------


def test_parser_csv_is_optional() -> None:
    args = cli.build_parser().parse_args(["Java", "--location", "Köln"])

    assert args.csv is None


def test_csv_with_dry_run_writes_file_without_database(
    recorder: Recorder, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    path = tmp_path / "stellen.csv"

    exit_code = cli.main(["Java", "--location", "Köln", "--dry-run", "--csv", str(path)])

    assert exit_code == 0
    assert path.exists()
    assert recorder.connected is False
    assert f"2 Stellen nach {path} exportiert." in capsys.readouterr().out


def test_csv_and_database_both_happen(recorder: Recorder, tmp_path: Path) -> None:
    path = tmp_path / "stellen.csv"

    exit_code = cli.main(["Java", "--location", "Köln", "--csv", str(path)])

    assert exit_code == 0
    assert path.exists()
    assert recorder.saved == JOBS


def test_csv_error_stops_before_database(
    recorder: Recorder, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    path = tmp_path / "gibt_es_nicht" / "stellen.csv"

    exit_code = cli.main(["Java", "--location", "Köln", "--csv", str(path)])

    assert exit_code == 1
    assert "Fehler: Ordner für die CSV-Datei existiert nicht" in capsys.readouterr().err
    assert recorder.connected is False
