"""Verbindung zur PostgreSQL-Datenbank aus Projekt 4.

Gleiches Vorgehen wie in job_search/db.py: Zugangsdaten aus der .env im
Repo-Wurzelordner, nie im Code.
"""

import os
from pathlib import Path

import psycopg
from dotenv import load_dotenv

from weekly_report.errors import ConfigError, DatabaseError

# Die .env liegt im Repo-Wurzelordner (Stellenlotse/), zwei Ebenen über diesem Paket
ENV_FILE = Path(__file__).resolve().parents[2] / ".env"
CONNECT_TIMEOUT_SECONDS = 5

# Zeitstempel (job.created_at) werden in deutscher Zeit ausgewertet. Sonst würde eine
# Stelle, die sonntags um 23:30 gefunden wurde, in UTC schon zur nächsten Woche zählen.
TIME_ZONE = "Europe/Berlin"


def _require_env(name: str) -> str:
    """Liest eine Umgebungsvariable oder bricht mit klarer Meldung ab."""
    value = os.environ.get(name)
    if not value:
        raise ConfigError(f"Umgebungsvariable {name} fehlt (in {ENV_FILE} eintragen).")
    return value


def connect(dbname: str | None = None) -> psycopg.Connection:
    """Baut eine Verbindung auf und stellt die Zeitzone auf deutsche Zeit.

    `dbname` überschreibt POSTGRES_DB, z. B. für die Test-Datenbank.
    """
    load_dotenv(ENV_FILE)
    host = os.environ.get("POSTGRES_HOST", "localhost")
    port = int(os.environ.get("POSTGRES_PORT", "5432"))
    dbname = dbname or _require_env("POSTGRES_DB")
    try:
        conn = psycopg.connect(
            host=host,
            port=port,
            dbname=dbname,
            user=_require_env("POSTGRES_USER"),
            password=_require_env("POSTGRES_PASSWORD"),
            connect_timeout=CONNECT_TIMEOUT_SECONDS,
            options=f"-c TimeZone={TIME_ZONE}",
        )
    except psycopg.OperationalError as error:
        # Nur die erste Zeile der Ursache, der Rest ist für Nutzer nicht hilfreich
        reason = str(error).strip().splitlines()[0] if str(error).strip() else "unbekannt"
        raise DatabaseError(
            f"Keine Verbindung zur Datenbank '{dbname}' auf {host}:{port}. "
            f"Läuft sie? (docker compose up -d) Ursache: {reason}"
        ) from error
    return conn
