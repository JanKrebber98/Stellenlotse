"""Speichern der gefundenen Stellen in der PostgreSQL-Datenbank aus Projekt 4.

Alle Werte werden als Parameter (%s) übergeben, nie per String-Zusammenbau.
So kann ein Stellentitel wie "O'Reilly" weder das SQL kaputt machen noch
für SQL-Injection missbraucht werden.
"""

import os
from collections.abc import Iterable
from pathlib import Path

import psycopg
from dotenv import load_dotenv

from job_search.errors import ChannelNotFoundError, ConfigError, DatabaseError
from job_search.models import Job

# Die .env liegt im Repo-Wurzelordner (Stellenlotse/), zwei Ebenen über diesem Paket
ENV_FILE = Path(__file__).resolve().parents[2] / ".env"
DEFAULT_CHANNEL = "Arbeitsagentur"
CONNECT_TIMEOUT_SECONDS = 5


def _require_env(name: str) -> str:
    """Liest eine Umgebungsvariable oder bricht mit klarer Meldung ab."""
    value = os.environ.get(name)
    if not value:
        raise ConfigError(f"Umgebungsvariable {name} fehlt (in {ENV_FILE} eintragen).")
    return value


def connect(dbname: str | None = None) -> psycopg.Connection:
    """Baut eine Verbindung auf. Zugangsdaten kommen aus der .env, nie aus dem Code.

    `dbname` überschreibt POSTGRES_DB, z. B. für die Test-Datenbank.
    Ist die Datenbank nicht erreichbar, gibt es einen DatabaseError mit Hinweis.
    """
    load_dotenv(ENV_FILE)
    host = os.environ.get("POSTGRES_HOST", "localhost")
    port = int(os.environ.get("POSTGRES_PORT", "5432"))
    dbname = dbname or _require_env("POSTGRES_DB")
    try:
        return psycopg.connect(
            host=host,
            port=port,
            dbname=dbname,
            user=_require_env("POSTGRES_USER"),
            password=_require_env("POSTGRES_PASSWORD"),
            connect_timeout=CONNECT_TIMEOUT_SECONDS,
        )
    except psycopg.OperationalError as error:
        # Nur die erste Zeile der Ursache, der Rest ist für Nutzer nicht hilfreich
        reason = str(error).strip().splitlines()[0] if str(error).strip() else "unbekannt"
        raise DatabaseError(
            f"Keine Verbindung zur Datenbank '{dbname}' auf {host}:{port}. "
            f"Läuft sie? (docker compose up -d) Ursache: {reason}"
        ) from error


def get_channel_id(conn: psycopg.Connection, name: str) -> int:
    """Gibt die id des Kanals zurück. Kanäle legt nur test_data.sql an, nicht dieses Tool."""
    row = conn.execute("SELECT id FROM channel WHERE name = %s", (name,)).fetchone()
    if row is None:
        raise ChannelNotFoundError(
            f"Kanal '{name}' fehlt in der Tabelle channel. Wurde db/test_data.sql geladen?"
        )
    channel_id: int = row[0]
    return channel_id


def get_or_create_company(conn: psycopg.Connection, name: str) -> int:
    """Gibt die id der Firma zurück und legt sie an, falls es sie noch nicht gibt.

    Trick: Mit DO NOTHING liefert RETURNING bei einer vorhandenen Firma keine Zeile.
    Das "leere" Update auf denselben Namen sorgt dafür, dass immer eine id zurückkommt.
    Voraussetzung: company.name ist UNIQUE.
    """
    row = conn.execute(
        """
        INSERT INTO company (name) VALUES (%s)
        ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name
        RETURNING id
        """,
        (name,),
    ).fetchone()
    assert row is not None  # RETURNING liefert durch DO UPDATE immer eine Zeile
    company_id: int = row[0]
    return company_id


def insert_job(conn: psycopg.Connection, job: Job, company_id: int, channel_id: int) -> bool:
    """Fügt eine Stelle ein. True = neu, False = gab es schon (gleiche reference_number)."""
    row = conn.execute(
        """
        INSERT INTO job (company_id, channel_id, title, location, url, reference_number)
        VALUES (%s, %s, %s, %s, %s, %s)
        ON CONFLICT (reference_number) DO NOTHING
        RETURNING id
        """,
        (company_id, channel_id, job.title, job.location, job.url, job.reference_number),
    ).fetchone()
    return row is not None


def save_jobs(
    conn: psycopg.Connection, jobs: Iterable[Job], channel_name: str = DEFAULT_CHANNEL
) -> tuple[int, int]:
    """Speichert alle Stellen in einer Transaktion und gibt (neu, übersprungen) zurück.

    Geht unterwegs etwas schief, wird alles zurückgerollt: kein halber Import.
    """
    inserted = 0
    skipped = 0
    with conn.transaction():
        channel_id = get_channel_id(conn, channel_name)
        for job in jobs:
            company_id = get_or_create_company(conn, job.company)
            if insert_job(conn, job, company_id, channel_id):
                inserted += 1
            else:
                skipped += 1
    return inserted, skipped
