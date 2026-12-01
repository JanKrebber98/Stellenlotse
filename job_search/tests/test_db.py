from dataclasses import replace

import psycopg
import pytest

from job_search.db import (
    connect,
    get_channel_id,
    get_or_create_company,
    insert_job,
    save_jobs,
)
from job_search.errors import ChannelNotFoundError, DatabaseError
from job_search.models import Job


def make_job(reference_number: str, company: str = "Neue Firma GmbH") -> Job:
    """Baut eine Test-Stelle; nur Referenznummer und Firma sind für die Tests wichtig."""
    return Job(
        reference_number=reference_number,
        title=f"Entwickler {reference_number}",
        company=company,
        location="Köln",
        url=f"https://www.arbeitsagentur.de/jobsuche/jobdetail/{reference_number}",
    )


def count_rows(conn: psycopg.Connection, query: str, value: str) -> int:
    row = conn.execute(query, (value,)).fetchone()
    assert row is not None
    count: int = row[0]
    return count


def test_get_channel_id_finds_existing_channel(db_conn: psycopg.Connection) -> None:
    assert get_channel_id(db_conn, "Arbeitsagentur") > 0


def test_get_channel_id_unknown_channel_raises(db_conn: psycopg.Connection) -> None:
    with pytest.raises(ChannelNotFoundError, match="Gibt es nicht"):
        get_channel_id(db_conn, "Gibt es nicht")


def test_get_or_create_company_creates_once(db_conn: psycopg.Connection) -> None:
    first_id = get_or_create_company(db_conn, "Neue Firma GmbH")
    second_id = get_or_create_company(db_conn, "Neue Firma GmbH")

    assert first_id == second_id
    assert count_rows(db_conn, "SELECT count(*) FROM company WHERE name = %s", "Neue Firma GmbH") == 1


def test_get_or_create_company_finds_existing(db_conn: psycopg.Connection) -> None:
    # Firma aus test_data.sql: es darf keine zweite Zeile entstehen
    get_or_create_company(db_conn, "Nordlicht Software GmbH")

    assert (
        count_rows(db_conn, "SELECT count(*) FROM company WHERE name = %s", "Nordlicht Software GmbH")
        == 1
    )


def test_insert_job_detects_duplicate(db_conn: psycopg.Connection) -> None:
    channel_id = get_channel_id(db_conn, "Arbeitsagentur")
    company_id = get_or_create_company(db_conn, "Neue Firma GmbH")
    job = make_job("TEST-1")

    assert insert_job(db_conn, job, company_id, channel_id) is True
    assert insert_job(db_conn, job, company_id, channel_id) is False


def test_insert_job_stores_all_fields(db_conn: psycopg.Connection) -> None:
    channel_id = get_channel_id(db_conn, "Arbeitsagentur")
    company_id = get_or_create_company(db_conn, "Neue Firma GmbH")
    insert_job(db_conn, make_job("TEST-1"), company_id, channel_id)

    row = db_conn.execute(
        """
        SELECT c.name, ch.name, j.title, j.location, j.url
        FROM job j
        JOIN company c  ON c.id = j.company_id
        JOIN channel ch ON ch.id = j.channel_id
        WHERE j.reference_number = %s
        """,
        ("TEST-1",),
    ).fetchone()

    assert row == (
        "Neue Firma GmbH",
        "Arbeitsagentur",
        "Entwickler TEST-1",
        "Köln",
        "https://www.arbeitsagentur.de/jobsuche/jobdetail/TEST-1",
    )


def test_save_jobs_counts_new_and_skipped(db_conn: psycopg.Connection) -> None:
    jobs = [make_job("TEST-1"), make_job("TEST-2")]

    assert save_jobs(db_conn, jobs) == (2, 0)
    # Zweiter Lauf mit denselben Stellen: alles Dubletten
    assert save_jobs(db_conn, jobs) == (0, 2)


def test_save_jobs_same_company_only_once(db_conn: psycopg.Connection) -> None:
    jobs = [make_job("TEST-1", "Doppel GmbH"), make_job("TEST-2", "Doppel GmbH")]

    save_jobs(db_conn, jobs)

    assert count_rows(db_conn, "SELECT count(*) FROM company WHERE name = %s", "Doppel GmbH") == 1


def test_save_jobs_unknown_channel_saves_nothing(db_conn: psycopg.Connection) -> None:
    with pytest.raises(ChannelNotFoundError):
        save_jobs(db_conn, [make_job("TEST-1")], channel_name="Gibt es nicht")

    assert count_rows(db_conn, "SELECT count(*) FROM job WHERE reference_number = %s", "TEST-1") == 0


def test_save_jobs_rolls_back_on_error(db_conn: psycopg.Connection) -> None:
    # Die erste Stelle ist gültig und wird eingefügt, die zweite verletzt
    # title NOT NULL. Danach darf auch die erste nicht mehr in der DB sein.
    broken = replace(make_job("TEST-2"), title=None)  # type: ignore[arg-type]

    with pytest.raises(psycopg.errors.NotNullViolation):
        save_jobs(db_conn, [make_job("TEST-1"), broken])

    assert count_rows(db_conn, "SELECT count(*) FROM job WHERE reference_number = %s", "TEST-1") == 0


def test_connect_without_database_raises_database_error(monkeypatch: pytest.MonkeyPatch) -> None:
    # Port 1: dort läuft garantiert keine Datenbank. Braucht kein Docker, und die .env
    # bleibt unverändert, weil load_dotenv gesetzte Umgebungsvariablen nicht überschreibt.
    monkeypatch.setenv("POSTGRES_HOST", "127.0.0.1")
    monkeypatch.setenv("POSTGRES_PORT", "1")
    # Windows wartet bei abgelehnter Verbindung bis zum Timeout: im Test kurz halten
    monkeypatch.setattr("job_search.db.CONNECT_TIMEOUT_SECONDS", 1)

    with pytest.raises(DatabaseError, match="docker compose up -d"):
        connect()
