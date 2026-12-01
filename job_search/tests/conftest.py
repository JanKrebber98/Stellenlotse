import json
from collections.abc import Callable, Iterator
from pathlib import Path
from typing import Any

import psycopg
import pytest
from psycopg import sql

from job_search.db import connect
from job_search.errors import JobSearchError

FIXTURES_DIR = Path(__file__).parent / "fixtures"
SQL_DIR = Path(__file__).resolve().parents[2] / "db"
TEST_DB_NAME = "stellenlotse_test"


@pytest.fixture
def load_fixture() -> Callable[[str], dict[str, Any]]:
    """Gibt eine Funktion zurück, die eine JSON-Datei aus tests/fixtures lädt."""

    def load(name: str) -> dict[str, Any]:
        with open(FIXTURES_DIR / name, encoding="utf-8") as file:
            return json.load(file)

    return load


def _run_sql_file(conn: psycopg.Connection, filename: str) -> None:
    """Führt eine komplette .sql-Datei aus db/ aus (mehrere Anweisungen am Stück)."""
    conn.execute((SQL_DIR / filename).read_text(encoding="utf-8"))  # type: ignore[arg-type]


@pytest.fixture(scope="session")
def test_db() -> Iterator[str]:
    """Legt eine eigene Test-Datenbank an und löscht sie am Ende wieder.

    Die echte Datenbank (POSTGRES_DB) wird nur zum Anlegen/Löschen benutzt,
    ihre Tabellen werden nie angefasst. Läuft keine Datenbank, werden die
    DB-Tests übersprungen statt rot zu werden.
    """
    try:
        admin = connect()
    except JobSearchError as error:  # ConfigError oder DatabaseError
        pytest.skip(f"Keine Datenbank erreichbar: {error}")
    admin.autocommit = True  # CREATE/DROP DATABASE geht nicht in einer Transaktion
    name = sql.Identifier(TEST_DB_NAME)
    admin.execute(sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(name))
    admin.execute(sql.SQL("CREATE DATABASE {}").format(name))

    with connect(TEST_DB_NAME) as conn:
        _run_sql_file(conn, "schema.sql")

    yield TEST_DB_NAME

    admin.execute(sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(name))
    admin.close()


@pytest.fixture
def db_conn(test_db: str) -> Iterator[psycopg.Connection]:
    """Verbindung zur Test-Datenbank mit frischen Testdaten für jeden Test.

    test_data.sql leert vorher alle Tabellen (TRUNCATE), dadurch beeinflussen
    sich die Tests nicht gegenseitig.
    """
    with connect(test_db) as conn:
        _run_sql_file(conn, "test_data.sql")
        conn.commit()
        yield conn
