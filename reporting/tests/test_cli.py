from datetime import date
from pathlib import Path
from typing import Self

import pytest

from weekly_report import cli
from weekly_report.errors import DatabaseError
from weekly_report.metrics import WeeklyReport
from weekly_report.period import ReportWeek


class FakeConnection:
    def __enter__(self) -> Self:
        return self

    def __exit__(self, *exc: object) -> None:
        pass


class Recorder:
    """Merkt sich, für welche Woche und mit welchem "heute" der Report gebaut wurde."""

    def __init__(self) -> None:
        self.week: ReportWeek | None = None
        self.today: date | None = None


@pytest.fixture
def recorder(monkeypatch: pytest.MonkeyPatch) -> Recorder:
    """Ersetzt Datenbank und heutiges Datum: Die CLI-Tests laufen ohne DB."""
    rec = Recorder()

    def fake_build_report(conn: object, week: ReportWeek, today: date) -> WeeklyReport:
        rec.week, rec.today = week, today
        return WeeklyReport(week, today, [], 0, [], [], [], [])

    monkeypatch.setattr(cli, "connect", FakeConnection)
    monkeypatch.setattr(cli, "build_report", fake_build_report)
    monkeypatch.setattr(cli, "today", lambda: date(2026, 12, 1))  # Dienstag in 2026-W49
    return rec


def test_default_is_running_week(recorder: Recorder, tmp_path: Path) -> None:
    exit_code = cli.main(["--output-dir", str(tmp_path)])

    assert exit_code == 0
    assert recorder.week == ReportWeek(2026, 49)
    assert (tmp_path / "report-2026-W49.md").exists()


def test_week_argument(recorder: Recorder, tmp_path: Path, capsys: pytest.CaptureFixture[str]) -> None:
    exit_code = cli.main(["--week", "2026-W48", "--output-dir", str(tmp_path)])

    path = tmp_path / "report-2026-W48.md"
    assert exit_code == 0
    assert recorder.week == ReportWeek(2026, 48)
    assert path.read_text(encoding="utf-8").startswith("# Wochenreport 2026-W48")
    assert f"Report für 2026-W48 gespeichert: {path}" in capsys.readouterr().out


def test_output_dir_is_created(recorder: Recorder, tmp_path: Path) -> None:
    target = tmp_path / "neu" / "ordner"

    cli.main(["--output-dir", str(target)])

    assert (target / "report-2026-W49.md").exists()


def test_stdout_writes_no_file(
    recorder: Recorder, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    exit_code = cli.main(["--stdout", "--output-dir", str(tmp_path)])

    assert exit_code == 0
    assert capsys.readouterr().out.startswith("# Wochenreport 2026-W49")
    assert list(tmp_path.iterdir()) == []


def test_invalid_week_is_argparse_error(recorder: Recorder, capsys: pytest.CaptureFixture[str]) -> None:
    with pytest.raises(SystemExit) as exit_info:
        cli.main(["--week", "2026-48"])

    assert exit_info.value.code == 2
    assert "Format JJJJ-Www" in capsys.readouterr().err


def test_database_error_gives_message_and_exit_code_1(
    monkeypatch: pytest.MonkeyPatch, recorder: Recorder, capsys: pytest.CaptureFixture[str]
) -> None:
    def failing_connect() -> FakeConnection:
        raise DatabaseError("Keine Verbindung zur Datenbank.")

    monkeypatch.setattr(cli, "connect", failing_connect)

    exit_code = cli.main([])

    assert exit_code == 1
    assert capsys.readouterr().err == "Fehler: Keine Verbindung zur Datenbank.\n"


def test_unwritable_output_gives_message(
    recorder: Recorder, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    # Eine Datei an der Stelle, wo der Ordner hin soll -> Ordner kann nicht angelegt werden
    blocker = tmp_path / "blockiert"
    blocker.write_text("x", encoding="utf-8")

    exit_code = cli.main(["--output-dir", str(blocker / "reports")])

    assert exit_code == 1
    assert "Fehler: Report konnte nicht nach" in capsys.readouterr().err
