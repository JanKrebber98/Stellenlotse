"""Kommandozeile: Stellen bei der Arbeitsagentur suchen und in der Datenbank speichern.

Aufruf (im Ordner job_search, .venv aktiv):
    python -m job_search "Java Entwickler" --location Köln --radius 25
    python -m job_search "Java Entwickler" --location Köln --dry-run
"""

import argparse

from job_search.api_client import fetch_all_jobs
from job_search.db import connect, save_jobs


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
        default=25,
        help="Umkreis um den Ort in Kilometern (Standard: 25).",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Stellen nur abrufen und anzeigen, nichts in der Datenbank speichern.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    """Einstiegspunkt. Gibt den Exit-Code zurück (0 = alles in Ordnung).

    `argv` ist im echten Aufruf None (argparse liest dann die Kommandozeile),
    in Tests wird eine Liste übergeben.
    """
    args = build_parser().parse_args(argv)

    # 1. Alle Seiten von der API holen
    jobs = fetch_all_jobs(args.query, args.location, args.radius)

    # 2. Bei --dry-run nur anzeigen, nichts speichern
    if args.dry_run:
        for job in jobs:
            print(f"{job.reference_number}  {job.title} | {job.company} | {job.location or '-'}")
        print(f"{len(jobs)} Stellen gefunden (Testlauf, nichts gespeichert).")
        return 0

    # 3. Speichern; Dubletten erkennt save_jobs über die Referenznummer
    with connect() as conn:
        inserted, skipped = save_jobs(conn, jobs)
    print(f"{len(jobs)} Stellen gefunden: {inserted} neu gespeichert, {skipped} schon vorhanden.")
    return 0
