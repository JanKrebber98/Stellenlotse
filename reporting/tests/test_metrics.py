from datetime import date
from decimal import Decimal

import psycopg

from weekly_report.metrics import (
    ChannelRate,
    StatusCount,
    applications_in_week,
    build_report,
    new_jobs_in_week,
    open_applications,
    response_rate_per_channel,
    responses_in_week,
    status_overview,
)
from weekly_report.period import ReportWeek

# Testdaten siehe SEED_SQL in conftest.py
WEEK = ReportWeek(2025, 10)  # 03.03.2025 bis 09.03.2025


def test_applications_in_week(db_conn: psycopg.Connection) -> None:
    rows = applications_in_week(db_conn, WEEK)

    assert [(r.company, r.applied_at, r.status) for r in rows] == [
        ("Nordlicht Software GmbH", date(2025, 3, 4), "interview"),
        ("Hafenkran Systems GmbH", date(2025, 3, 6), "applied"),
    ]


def test_responses_in_week(db_conn: psycopg.Connection) -> None:
    # Gespräch am 08.03. und Absage am 05.03.
    assert responses_in_week(db_conn, WEEK) == 2


def test_response_rate_per_channel_until_end_of_week(db_conn: psycopg.Connection) -> None:
    rates = response_rate_per_channel(db_conn, WEEK.end)

    # Geplante Bewerbung und Bewerbung aus der Folgewoche zählen nicht
    assert rates == [
        ChannelRate("LinkedIn", 1, 1, Decimal("100.0")),
        ChannelRate("Stepstone", 2, 1, Decimal("50.0")),
        ChannelRate("Arbeitsagentur", 1, 0, Decimal("0.0")),
        ChannelRate("Indeed", 1, 0, Decimal("0.0")),
    ]


def test_open_applications_older_than_14_days(db_conn: psycopg.Connection) -> None:
    rows = open_applications(db_conn, reference_date=date(2025, 3, 9))

    # Moorbach (27 Tage) ja, Blauberg (10 Tage) und Hafenkran (3 Tage) noch nicht
    assert [(r.company, r.days_without_response) for r in rows] == [("Moorbach Media GmbH", 27)]


def test_open_applications_exactly_14_days_is_not_yet_overdue(db_conn: psycopg.Connection) -> None:
    # Blauberg: beworben am 27.02. -> am 13.03. genau 14 Tage, am 14.03. 15 Tage
    assert "Blauberg Data GmbH" not in [r.company for r in open_applications(db_conn, date(2025, 3, 13))]
    assert "Blauberg Data GmbH" in [r.company for r in open_applications(db_conn, date(2025, 3, 14))]


def test_new_jobs_respects_german_time_zone(db_conn: psycopg.Connection) -> None:
    titles = [j.title for j in new_jobs_in_week(db_conn, WEEK)]

    # Sonntag 23:30 deutscher Zeit gehört noch zur Woche (in UTC wäre es auch noch Sonntag,
    # aber Montag 00:30 deutscher Zeit wäre in UTC Sonntag 23:30 und darf NICHT mitzählen)
    assert titles == ["Neue Stelle Mittwoch", "Neue Stelle Sonntag spät"]


def test_status_overview_includes_zero_counts(db_conn: psycopg.Connection) -> None:
    assert status_overview(db_conn) == [
        StatusCount("planned", 1),
        StatusCount("applied", 4),
        StatusCount("interview", 1),
        StatusCount("rejected", 1),
        StatusCount("offer", 0),
    ]


def test_build_report_uses_sunday_as_reference_for_past_weeks(db_conn: psycopg.Connection) -> None:
    report = build_report(db_conn, WEEK, today=date(2026, 12, 1))

    assert report.reference_date == date(2025, 3, 9)
    assert len(report.applications) == 2
    assert report.responses_received == 2
    assert len(report.new_jobs) == 2


def test_build_report_uses_today_for_running_week(db_conn: psycopg.Connection) -> None:
    # Mittwoch in der Testwoche: Stichtag ist heute, nicht der (noch kommende) Sonntag
    report = build_report(db_conn, WEEK, today=date(2025, 3, 5))

    assert report.reference_date == date(2025, 3, 5)
