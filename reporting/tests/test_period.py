from datetime import date

import pytest

from weekly_report.period import ReportWeek


def test_parse_valid_week() -> None:
    week = ReportWeek.parse("2026-W48")

    assert (week.year, week.week) == (2026, 48)
    assert week.label == "2026-W48"


def test_start_end_and_last_day() -> None:
    week = ReportWeek.parse("2025-W10")

    assert week.start == date(2025, 3, 3)  # Montag
    assert week.last_day == date(2025, 3, 9)  # Sonntag
    assert week.end == date(2025, 3, 10)  # exklusiv: Montag danach


def test_label_has_two_digit_week() -> None:
    assert ReportWeek(2026, 1).label == "2026-W01"


@pytest.mark.parametrize("text", ["2026-48", "2026W48", "26-W48", "2026-W4", "KW48", ""])
def test_parse_rejects_wrong_format(text: str) -> None:
    with pytest.raises(ValueError, match="Format JJJJ-Www"):
        ReportWeek.parse(text)


def test_parse_rejects_week_that_does_not_exist() -> None:
    # 2025 hat nur 52 ISO-Wochen, 2026 dagegen 53
    with pytest.raises(ValueError, match="gibt es nicht"):
        ReportWeek.parse("2025-W53")
    assert ReportWeek.parse("2026-W53").start == date(2026, 12, 28)


def test_containing_handles_year_boundary() -> None:
    # Der 01.01.2027 ist ein Freitag und gehört nach ISO noch zur Woche 2026-W53
    assert ReportWeek.containing(date(2027, 1, 1)).label == "2026-W53"
    assert ReportWeek.containing(date(2026, 12, 1)).label == "2026-W49"
