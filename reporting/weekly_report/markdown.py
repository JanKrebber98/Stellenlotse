"""Wandelt einen WeeklyReport in Markdown um.

Reine Text-Funktionen ohne Datenbank: Dadurch lassen sie sich einfach testen.
"""

from collections.abc import Sequence
from datetime import date
from decimal import Decimal

from weekly_report.metrics import WeeklyReport

# Anzeige der ENUM-Werte aus application_status auf Deutsch
STATUS_LABELS = {
    "planned": "geplant",
    "applied": "beworben",
    "interview": "Gespräch",
    "rejected": "Absage",
    "offer": "Angebot",
}

WEEKDAYS = ["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"]


def format_date(day: date) -> str:
    """Deutsches Datum, z. B. 23.11.2026."""
    return day.strftime("%d.%m.%Y")


def format_percent(value: Decimal) -> str:
    """Prozent mit deutschem Dezimalkomma, z. B. 66,7 %."""
    return f"{value:.1f} %".replace(".", ",")


def status_label(status: str) -> str:
    return STATUS_LABELS.get(status, status)


class Markdown(str):
    """Text, der schon fertiges (und bereits maskiertes) Markdown ist, z. B. ein Link."""


def escape_cell(value: object) -> str:
    """Macht einen Wert tabellentauglich: | würde sonst eine neue Spalte beginnen."""
    if isinstance(value, Markdown):
        return value  # schon maskiert, nicht doppelt maskieren
    if value is None:
        return "–"
    text = str(value).replace("\r", " ").replace("\n", " ").strip()
    return text.replace("|", "\\|") or "–"


def table(headers: Sequence[str], rows: Sequence[Sequence[object]]) -> str:
    """Markdown-Tabelle. Bei 0 Zeilen ein kurzer Hinweis statt leerer Tabelle."""
    if not rows:
        return "_Keine Einträge._"
    lines = [
        "| " + " | ".join(headers) + " |",
        "|" + "|".join("---" for _ in headers) + "|",
    ]
    lines += ["| " + " | ".join(escape_cell(cell) for cell in row) + " |" for row in rows]
    return "\n".join(lines)


def link(text: str, url: str | None) -> Markdown:
    """Markdown-Link, falls es eine URL gibt. Eckige Klammern im Text würden den Link zerstören."""
    label = escape_cell(text).replace("[", "\\[").replace("]", "\\]")
    return Markdown(f"[{label}]({url})" if url else label)


def render_report(report: WeeklyReport, created_on: date) -> str:
    """Erzeugt den kompletten Report als Markdown-Text."""
    week = report.week
    start_day = WEEKDAYS[week.start.weekday()]
    end_day = WEEKDAYS[week.last_day.weekday()]

    sections = [
        f"# Wochenreport {week.label}",
        (
            # Zwei Leerzeichen am Zeilenende = Zeilenumbruch in Markdown
            f"Zeitraum: {start_day} {format_date(week.start)} – "
            f"{end_day} {format_date(week.last_day)}  \n"
            f"Erstellt am {format_date(created_on)}"
        ),
        "## Überblick",
        "\n".join(
            [
                f"- Abgeschickte Bewerbungen: **{len(report.applications)}**",
                f"- Erhaltene Antworten: **{report.responses_received}**",
                f"- Neu gefundene Stellen: **{len(report.new_jobs)}**",
                f"- Offen seit mehr als 14 Tagen: **{len(report.open_applications)}**",
            ]
        ),
        "## Bewerbungen dieser Woche",
        table(
            ["Datum", "Firma", "Stelle", "Status"],
            [
                [format_date(a.applied_at), a.company, a.job_title, status_label(a.status)]
                for a in report.applications
            ],
        ),
        "## Rücklaufquote pro Kanal",
        "Alle bis Ende der Woche abgeschickten Bewerbungen. Antwort = Gespräch, Absage oder Angebot.",
        table(
            ["Kanal", "Abgeschickt", "Mit Antwort", "Rücklauf"],
            [
                [r.channel, r.sent, r.with_response, format_percent(r.response_rate_pct)]
                for r in report.channel_rates
            ],
        ),
        "## Nachfassen: offen seit mehr als 14 Tagen",
        f"Stand: {format_date(report.reference_date)}",
        table(
            ["Beworben am", "Firma", "Stelle", "Tage ohne Antwort"],
            [
                [format_date(o.applied_at), o.company, o.job_title, o.days_without_response]
                for o in report.open_applications
            ],
        ),
        "## Neu gefundene Stellen",
        table(
            ["Firma", "Stelle", "Ort", "Kanal"],
            [[j.company, link(j.title, j.url), j.location, j.channel] for j in report.new_jobs],
        ),
        "## Status aller Bewerbungen",
        table(
            ["Status", "Anzahl"],
            [[status_label(s.status), s.total] for s in report.status_counts],
        ),
    ]
    return "\n\n".join(sections) + "\n"
