"""Kommandozeile: Stellen bei der Arbeitsagentur suchen und in der Datenbank speichern.

Aufruf (im Ordner job_search, .venv aktiv):
    python -m job_search "Java Entwickler" --location Köln --radius 25
    python -m job_search "Java Entwickler" --location Köln --dry-run
    python -m job_search "Java Entwickler" --location Köln --csv stellen.csv
"""

import argparse
import sys
from pathlib import Path

from job_search.api_client import fetch_all_jobs
from job_search.csv_export import write_jobs_csv
from job_search.db import connect, save_jobs
from job_search.errors import JobSearchError

# Exit-Codes: 0 = ok, 1 = erwarteter Fehler, 2 = falsche Argumente (argparse), 130 = Strg+C
EXIT_OK = 0
EXIT_ERROR = 1
EXIT_INTERRUPTED = 130


def build_parser() -> argparse.ArgumentParser:
    """Definiert die Argumente. argparse erzeugt daraus auch die Hilfe (--help)."""
    parser = argparse.ArgumentParser(
        prog="python -m job_search",
        description="Sucht Stellen in der Jobbörse der Arbeitsagentur und speichert sie in der Datenbank.",
    )
    parser.add_argument(
        "query",
        help='Suchbegriff, z. B. "Java Entwickler" (mit Leerzeichen in Anführungszeichen).',
    )
    parser.add_argument(
        "--location",
        required=True,
        help="Ort, um den herum gesucht wird, z. B. Köln.",
    )
    parser.add_argument(
        "--radius",
        type=int,
        default=100,
        help="Umkreis um den Ort in Kilometern (Standard: 100).",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Stellen nur abrufen und anzeigen, nichts in der Datenbank speichern.",
    )
    parser.add_argument(
        "--csv",
        type=Path,
        metavar="DATEI",
        help="Stellen zusätzlich als CSV-Datei speichern (Trenner ;, für Excel). "
        "Funktioniert auch zusammen mit --dry-run.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    """Einstiegspunkt. Gibt den Exit-Code zurück (0 = alles in Ordnung).

    `argv` ist im echten Aufruf None (argparse liest dann die Kommandozeile),
    in Tests wird eine Liste übergeben.
    """
    # Fehler bei den Argumenten behandelt argparse selbst (Meldung + Exit-Code 2)
    args = build_parser().parse_args(argv)

    try:
        return _run(args)
    except JobSearchError as error:
        # Erwartete Fehler (API, Datenbank, Konfiguration): kurze Meldung statt Traceback.
        # Programmierfehler werden bewusst NICHT abgefangen und zeigen weiter den Traceback.
        print(f"Fehler: {error}", file=sys.stderr)
        return EXIT_ERROR
    except KeyboardInterrupt:
        print("Abgebrochen.", file=sys.stderr)
        return EXIT_INTERRUPTED


def _run(args: argparse.Namespace) -> int:
    """Der eigentliche Ablauf: abrufen, anzeigen oder speichern."""
    # 1. Alle Seiten von der API holen. Scheitert eine Seite, wird nichts gespeichert.
    jobs = fetch_all_jobs(args.query, args.location, args.radius)

    if not jobs:
        print(
            f"Keine Stellen gefunden für '{args.query}' in {args.location} (Umkreis {args.radius} km)."
        )
        return EXIT_OK

    # 2. Optional als CSV exportieren. Bewusst vor der Datenbank: Die Datei entsteht
    #    auch bei --dry-run und auch dann, wenn die Datenbank nicht erreichbar ist.
    if args.csv is not None:
        count = write_jobs_csv(jobs, args.csv)
        print(f"{count} Stellen nach {args.csv} exportiert.")

    # 3. Bei --dry-run nur anzeigen, nichts in der Datenbank speichern
    if args.dry_run:
        for job in jobs:
            print(
                f"{job.reference_number}  {job.title} | {job.company} | {job.location or '-'}"
            )
        print(f"{len(jobs)} Stellen gefunden (Testlauf, nichts gespeichert).")
        return EXIT_OK

    # 4. Speichern; Dubletten erkennt save_jobs über die Referenznummer
    with connect() as conn:
        inserted, skipped = save_jobs(conn, jobs)
    print(
        f"{len(jobs)} Stellen gefunden: {inserted} neu gespeichert, {skipped} schon vorhanden."
    )
    return EXIT_OK
