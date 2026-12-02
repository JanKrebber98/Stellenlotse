from collections.abc import Iterator
from pathlib import Path

import psycopg
import pytest
from psycopg import sql

from weekly_report.db import connect
from weekly_report.errors import ReportError

SQL_DIR = Path(__file__).resolve().parents[2] / "db"
TEST_DB_NAME = "stellenlotse_report_test"

# Feste Testwoche: 2025-W10 = Montag 03.03.2025 bis Sonntag 09.03.2025.
# Feste Daten statt current_date, damit die erwarteten Werte immer gleich sind.
SEED_SQL = """
-- CASCADE: webhook_event (Projekt 8) verweist auf application
TRUNCATE application RESTART IDENTITY CASCADE;

INSERT INTO application (job_id, applied_at, status, response_at, notes)
SELECT j.id, v.applied_at::date, v.status::application_status, v.response_at::date, 'Report-Test'
FROM (VALUES
  -- in der Woche abgeschickt, Antwort in der Woche (LinkedIn)
  ('Nordlicht Software GmbH',   'Java Backend Developer',         '2025-03-04', 'interview', '2025-03-08'),
  -- in der Woche abgeschickt, noch offen (Stepstone)
  ('Hafenkran Systems GmbH',    'Full Stack Developer',           '2025-03-06', 'applied',   NULL),
  -- vorher abgeschickt, offen seit 27 Tagen am 09.03. (Indeed) -> nachfassen
  ('Moorbach Media GmbH',       'Webentwickler',                  '2025-02-10', 'applied',   NULL),
  -- vorher abgeschickt, Absage in der Woche (Stepstone)
  ('Feldmark Tech GmbH',        'Softwareentwickler Java/Spring', '2025-02-20', 'rejected',  '2025-03-05'),
  -- offen seit 10 Tagen am 09.03. (Arbeitsagentur) -> noch nicht nachfassen
  ('Blauberg Data GmbH',        'Junior Data Engineer',           '2025-02-27', 'applied',   NULL),
  -- erst in der Folgewoche abgeschickt -> zählt für 2025-W10 nirgends (LinkedIn)
  ('Wolkenwerk GmbH',           'Data Engineer (Python)',         '2025-03-10', 'applied',   NULL),
  -- nur geplant -> zählt bei Quoten nicht
  ('Brückenbau Digital GmbH',   'Full Stack Developer',           NULL,         'planned',   NULL)
) AS v(company, title, applied_at, status, response_at)
JOIN company c ON c.name = v.company
JOIN job j     ON j.company_id = c.id AND j.title = v.title;

-- Neu gefundene Stellen mit festen Zeitstempeln in deutscher Zeit
INSERT INTO job (company_id, channel_id, title, location, url, reference_number, created_at)
SELECT c.id, ch.id, v.title, v.location, v.url, v.ref, v.created_at::timestamptz
FROM (VALUES
  ('Nordlicht Software GmbH', 'Arbeitsagentur', 'Neue Stelle Mittwoch', 'Köln', 'https://example.org/1', 'R-1', '2025-03-05 10:00 Europe/Berlin'),
  ('Wolkenwerk GmbH',         'Arbeitsagentur', 'Neue Stelle Sonntag spät', 'Köln', NULL,          'R-2', '2025-03-09 23:30 Europe/Berlin'),
  ('Wolkenwerk GmbH',         'Arbeitsagentur', 'Vorwoche Sonntag spät', 'Köln', NULL,             'R-3', '2025-03-02 23:30 Europe/Berlin'),
  ('Wolkenwerk GmbH',         'Arbeitsagentur', 'Folgewoche Montag früh', 'Köln', NULL,            'R-4', '2025-03-10 00:30 Europe/Berlin')
) AS v(company, channel, title, location, url, ref, created_at)
JOIN company c  ON c.name = v.company
JOIN channel ch ON ch.name = v.channel;
"""


def _run_sql(conn: psycopg.Connection, text: str) -> None:
    """Führt mehrere SQL-Anweisungen am Stück aus (Dateiinhalt oder SEED_SQL)."""
    conn.execute(text)  # type: ignore[arg-type]


@pytest.fixture(scope="session")
def test_db() -> Iterator[str]:
    """Eigene Test-Datenbank mit Schema; wird am Ende wieder gelöscht.

    Die echte Datenbank wird nur zum Anlegen/Löschen benutzt. Läuft keine
    Datenbank, werden die DB-Tests übersprungen statt rot zu werden.
    """
    try:
        admin = connect()
    except ReportError as error:
        pytest.skip(f"Keine Datenbank erreichbar: {error}")
    admin.autocommit = True  # CREATE/DROP DATABASE geht nicht in einer Transaktion
    name = sql.Identifier(TEST_DB_NAME)
    admin.execute(sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(name))
    admin.execute(sql.SQL("CREATE DATABASE {}").format(name))

    with connect(TEST_DB_NAME) as conn:
        _run_sql(conn, (SQL_DIR / "schema.sql").read_text(encoding="utf-8"))

    yield TEST_DB_NAME

    admin.execute(sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(name))
    admin.close()


@pytest.fixture
def db_conn(test_db: str) -> Iterator[psycopg.Connection]:
    """Verbindung mit frischen Daten: test_data.sql (Firmen, Stellen, Kanäle) + feste Testwoche."""
    with connect(test_db) as conn:
        _run_sql(conn, (SQL_DIR / "test_data.sql").read_text(encoding="utf-8"))
        _run_sql(conn, SEED_SQL)
        conn.commit()
        yield conn
