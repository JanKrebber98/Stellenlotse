from datetime import date
from decimal import Decimal

from weekly_report.markdown import (
    escape_cell,
    format_percent,
    link,
    render_report,
    table,
)
from weekly_report.metrics import (
    ApplicationRow,
    ChannelRate,
    NewJob,
    OpenApplication,
    StatusCount,
    WeeklyReport,
)
from weekly_report.period import ReportWeek


def make_report(**changes: object) -> WeeklyReport:
    """Kleiner, fester Report; einzelne Felder lassen sich per Argument ersetzen."""
    values: dict[str, object] = {
        "week": ReportWeek(2025, 10),
        "reference_date": date(2025, 3, 9),
        "applications": [ApplicationRow("Firma A", "Java Dev", date(2025, 3, 4), "interview")],
        "responses_received": 2,
        "channel_rates": [ChannelRate("Stepstone", 3, 2, Decimal("66.7"))],
        "open_applications": [OpenApplication("Firma B", "Web Dev", date(2025, 2, 10), 27)],
        "new_jobs": [NewJob("Firma C", "Python Dev", "Köln", "Arbeitsagentur", "https://example.org/1")],
        "status_counts": [StatusCount("applied", 4), StatusCount("offer", 0)],
    }
    values.update(changes)
    return WeeklyReport(**values)  # type: ignore[arg-type]


def test_header_with_period_and_creation_date() -> None:
    text = render_report(make_report(), created_on=date(2025, 3, 10))

    assert text.startswith("# Wochenreport 2025-W10\n")
    assert "Zeitraum: Mo 03.03.2025 – So 09.03.2025" in text
    assert "Erstellt am 10.03.2025" in text


def test_overview_counts() -> None:
    text = render_report(make_report(), created_on=date(2025, 3, 10))

    assert "- Abgeschickte Bewerbungen: **1**" in text
    assert "- Erhaltene Antworten: **2**" in text
    assert "- Neu gefundene Stellen: **1**" in text
    assert "- Offen seit mehr als 14 Tagen: **1**" in text


def test_tables_use_german_formats_and_labels() -> None:
    text = render_report(make_report(), created_on=date(2025, 3, 10))

    assert "| 04.03.2025 | Firma A | Java Dev | Gespräch |" in text
    assert "| Stepstone | 3 | 2 | 66,7 % |" in text
    assert "| 10.02.2025 | Firma B | Web Dev | 27 |" in text
    assert "| Firma C | [Python Dev](https://example.org/1) | Köln | Arbeitsagentur |" in text
    assert "| beworben | 4 |" in text
    assert "| Angebot | 0 |" in text


def test_empty_sections_show_hint() -> None:
    report = make_report(applications=[], open_applications=[], new_jobs=[])

    text = render_report(report, created_on=date(2025, 3, 10))

    assert text.count("_Keine Einträge._") == 3


def test_escape_cell_masks_pipe_and_newline() -> None:
    assert escape_cell("Java | Kotlin\nDev") == "Java \\| Kotlin Dev"
    assert escape_cell(None) == "–"
    assert escape_cell("") == "–"


def test_link_is_not_escaped_twice() -> None:
    cell = link("C# | .NET [Senior]", "https://example.org/x")

    assert table(["Stelle"], [[cell]]).splitlines()[-1] == (
        "| [C# \\| .NET \\[Senior\\]](https://example.org/x) |"
    )


def test_link_without_url_is_plain_text() -> None:
    assert link("Ohne Link", None) == "Ohne Link"


def test_format_percent_uses_decimal_comma() -> None:
    assert format_percent(Decimal("50.0")) == "50,0 %"
    assert format_percent(Decimal("100.0")) == "100,0 %"
