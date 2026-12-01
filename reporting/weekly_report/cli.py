"""Kommandozeile: Wochenreport aus der Datenbank als Markdown-Datei erzeugen.

Aufruf (im Ordner reporting, .venv aktiv):
    python -m weekly_report                    # laufende Woche
    python -m weekly_report --week 2026-W48    # bestimmte Woche
    python -m weekly_report --stdout           # nur anzeigen, keine Datei
"""

import argparse
import sys
from datetime import date
from pathlib import Path

from weekly_report.db import connect
from weekly_report.errors import OutputError, ReportError
from weekly_report.markdown import render_report
from weekly_report.metrics import build_report
from weekly_report.period import ReportWeek

# Standardordner: reports/ im Repo-Wurzelordner (per .gitignore ausgeschlossen)
DEFAULT_OUTPUT_DIR = Path(__file__).resolve().parents[2] / "reports"

EXIT_OK = 0
EXIT_ERROR = 1
EXIT_INTERRUPTED = 130


def today() -> date:
    """Eigene Funktion, damit Tests das heutige Datum festlegen können."""
    return date.today()


def parse_week(text: str) -> ReportWeek:
    """Typ-Funktion für argparse: Fehler werden als argparse-Meldung (Exit-Code 2) gezeigt."""
    try:
        return ReportWeek.parse(text)
    except ValueError as error:
        raise argparse.ArgumentTypeError(str(error)) from error


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="python -m weekly_report",
        description="Erstellt einen Wochenreport des Bewerbungs-Trackers als Markdown-Datei.",
    )
    parser.add_argument(
        "--week",
        type=parse_week,
        metavar="JJJJ-Www",
        help="Kalenderwoche nach ISO, z. B. 2026-W48 (Standard: laufende Woche).",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=DEFAULT_OUTPUT_DIR,
        metavar="ORDNER",
        help="Zielordner für die Datei report-JJJJ-Www.md (Standard: reports/ im Repo).",
    )
    parser.add_argument(
        "--stdout",
        action="store_true",
        help="Report nur im Terminal ausgeben, keine Datei schreiben.",
    )
    return parser


def report_path(output_dir: Path, week: ReportWeek) -> Path:
    return output_dir / f"report-{week.label}.md"


def write_report(text: str, path: Path) -> None:
    """Schreibt den Report. Der Ordner wird bei Bedarf angelegt."""
    try:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
    except OSError as error:
        raise OutputError(f"Report konnte nicht nach {path} geschrieben werden: {error}") from error


def main(argv: list[str] | None = None) -> int:
    """Einstiegspunkt. Gibt den Exit-Code zurück (0 = alles in Ordnung)."""
    args = build_parser().parse_args(argv)
    try:
        return _run(args)
    except ReportError as error:
        # Erwartete Fehler: kurze Meldung statt Traceback. Programmierfehler bleiben sichtbar.
        print(f"Fehler: {error}", file=sys.stderr)
        return EXIT_ERROR
    except KeyboardInterrupt:
        print("Abgebrochen.", file=sys.stderr)
        return EXIT_INTERRUPTED


def _run(args: argparse.Namespace) -> int:
    current_day = today()
    week: ReportWeek = args.week or ReportWeek.containing(current_day)

    with connect() as conn:
        report = build_report(conn, week, current_day)
    text = render_report(report, created_on=current_day)

    if args.stdout:
        print(text, end="")
        return EXIT_OK

    path = report_path(args.output_dir, week)
    write_report(text, path)
    print(f"Report für {week.label} gespeichert: {path}")
    return EXIT_OK
