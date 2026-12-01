"""Kennzahlen für den Wochenreport, je Kennzahl eine Funktion.

Die Abfragen sind an db/queries.sql angelehnt. Unterschied: Der Zeitraum ist
nicht fest eingebaut (current_date), sondern kommt als Parameter (%s). So lässt
sich auch der Report einer vergangenen Woche erzeugen, und es wird nie ein Wert
in den SQL-String hineinkopiert.
"""

from dataclasses import dataclass
from datetime import date, timedelta
from decimal import Decimal

import psycopg

from weekly_report.period import ReportWeek

# Bewerbungen ohne Antwort, die älter als so viele Tage sind, gelten als "nachfassen"
FOLLOW_UP_AFTER_DAYS = 14


@dataclass(frozen=True)
class ApplicationRow:
    company: str
    job_title: str
    applied_at: date
    status: str


@dataclass(frozen=True)
class ChannelRate:
    channel: str
    sent: int
    with_response: int
    response_rate_pct: Decimal


@dataclass(frozen=True)
class OpenApplication:
    company: str
    job_title: str
    applied_at: date
    days_without_response: int


@dataclass(frozen=True)
class NewJob:
    company: str
    title: str
    location: str | None
    channel: str | None
    url: str | None


@dataclass(frozen=True)
class StatusCount:
    status: str
    total: int


@dataclass(frozen=True)
class WeeklyReport:
    """Alle Kennzahlen einer Woche. Wird von markdown.py in Text umgewandelt."""

    week: ReportWeek
    reference_date: date
    applications: list[ApplicationRow]
    responses_received: int
    channel_rates: list[ChannelRate]
    open_applications: list[OpenApplication]
    new_jobs: list[NewJob]
    status_counts: list[StatusCount]


def applications_in_week(conn: psycopg.Connection, week: ReportWeek) -> list[ApplicationRow]:
    """Bewerbungen, die in dieser Woche abgeschickt wurden."""
    rows = conn.execute(
        """
        SELECT c.name, j.title, a.applied_at, a.status::text
        FROM application a
        JOIN job j     ON j.id = a.job_id
        JOIN company c ON c.id = j.company_id
        WHERE a.applied_at >= %s AND a.applied_at < %s
        ORDER BY a.applied_at, c.name
        """,
        (week.start, week.end),
    ).fetchall()
    return [ApplicationRow(*row) for row in rows]


def responses_in_week(conn: psycopg.Connection, week: ReportWeek) -> int:
    """Anzahl der Antworten (response_at), die in dieser Woche eingegangen sind."""
    row = conn.execute(
        "SELECT count(*) FROM application WHERE response_at >= %s AND response_at < %s",
        (week.start, week.end),
    ).fetchone()
    assert row is not None  # count(*) liefert immer eine Zeile
    total: int = row[0]
    return total


def response_rate_per_channel(conn: psycopg.Connection, until: date) -> list[ChannelRate]:
    """Rücklaufquote pro Kanal für alle bis `until` (exklusiv) abgeschickten Bewerbungen.

    Wie Abfrage 1 in queries.sql: "Antwort" = Status interview, rejected oder offer.
    """
    rows = conn.execute(
        """
        SELECT
            ch.name,
            count(*),
            count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer')),
            round(
                100.0 * count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer'))
                / count(*),
                1
            ) AS response_rate_pct
        FROM application a
        JOIN job j      ON j.id = a.job_id
        JOIN channel ch ON ch.id = j.channel_id
        WHERE a.status <> 'planned'
          AND a.applied_at < %s
        GROUP BY ch.name
        ORDER BY response_rate_pct DESC, ch.name
        """,
        (until,),
    ).fetchall()
    return [ChannelRate(*row) for row in rows]


def open_applications(
    conn: psycopg.Connection, reference_date: date, min_days: int = FOLLOW_UP_AFTER_DAYS
) -> list[OpenApplication]:
    """Bewerbungen ohne Antwort (Status applied), die am Stichtag älter als `min_days` sind.

    Wie Abfrage 2 in queries.sql, nur mit Stichtag statt current_date.
    """
    rows = conn.execute(
        """
        SELECT c.name, j.title, a.applied_at, %s - a.applied_at AS days_without_response
        FROM application a
        JOIN job j     ON j.id = a.job_id
        JOIN company c ON c.id = j.company_id
        WHERE a.status = 'applied'
          AND a.applied_at < %s
        ORDER BY a.applied_at, c.name
        """,
        (reference_date, reference_date - timedelta(days=min_days)),
    ).fetchall()
    return [OpenApplication(*row) for row in rows]


def new_jobs_in_week(conn: psycopg.Connection, week: ReportWeek) -> list[NewJob]:
    """Stellen, die in dieser Woche in die Datenbank kamen (z. B. über job_search).

    created_at ist ein Zeitstempel. Die Datumsgrenzen werden in der Zeitzone der
    Verbindung (Europe/Berlin, siehe db.py) zu Mitternacht umgerechnet.
    """
    rows = conn.execute(
        """
        SELECT c.name, j.title, j.location, ch.name, j.url
        FROM job j
        JOIN company c       ON c.id = j.company_id
        LEFT JOIN channel ch ON ch.id = j.channel_id
        WHERE j.created_at >= %s::date AND j.created_at < %s::date
        ORDER BY j.created_at, c.name
        """,
        (week.start, week.end),
    ).fetchall()
    return [NewJob(*row) for row in rows]


def status_overview(conn: psycopg.Connection) -> list[StatusCount]:
    """Anzahl aller Bewerbungen je Status, auch Status mit 0 (wie Abfrage 9)."""
    rows = conn.execute(
        """
        SELECT s.status::text, count(a.id)
        FROM unnest(enum_range(NULL::application_status)) AS s(status)
        LEFT JOIN application a ON a.status = s.status
        GROUP BY s.status
        ORDER BY s.status
        """
    ).fetchall()
    return [StatusCount(*row) for row in rows]


def build_report(conn: psycopg.Connection, week: ReportWeek, today: date) -> WeeklyReport:
    """Sammelt alle Kennzahlen der Woche.

    Stichtag für "offen seit X Tagen" ist der Sonntag der Woche, bei der laufenden
    Woche aber höchstens heute. Sonst würden Tage gezählt, die noch gar nicht vorbei sind.
    """
    reference_date = min(today, week.last_day)
    return WeeklyReport(
        week=week,
        reference_date=reference_date,
        applications=applications_in_week(conn, week),
        responses_received=responses_in_week(conn, week),
        channel_rates=response_rate_per_channel(conn, week.end),
        open_applications=open_applications(conn, reference_date),
        new_jobs=new_jobs_in_week(conn, week),
        status_counts=status_overview(conn),
    )
