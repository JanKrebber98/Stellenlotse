"""Kalenderwoche nach ISO 8601 (Montag bis Sonntag), z. B. "2026-W48"."""

import re
from dataclasses import dataclass
from datetime import date, timedelta

_WEEK_PATTERN = re.compile(r"^(\d{4})-W(\d{2})$")


@dataclass(frozen=True)
class ReportWeek:
    """Eine ISO-Kalenderwoche. `start` ist der Montag, `end` der Montag danach.

    `end` ist exklusiv: Abfragen nutzen `>= start AND < end`. So zählt der
    ganze Sonntag mit, auch Zeitstempel kurz vor Mitternacht.
    """

    year: int
    week: int

    def __post_init__(self) -> None:
        # Wirft ValueError für ungültige Wochen, z. B. 2025-W53 (2025 hat nur 52 Wochen)
        date.fromisocalendar(self.year, self.week, 1)

    @classmethod
    def parse(cls, text: str) -> "ReportWeek":
        """Liest "2026-W48". Wirft ValueError mit deutscher Meldung bei falschem Format."""
        match = _WEEK_PATTERN.match(text.strip())
        if match is None:
            raise ValueError(f"'{text}' ist keine Kalenderwoche im Format JJJJ-Www, z. B. 2026-W48.")
        year, week = int(match.group(1)), int(match.group(2))
        try:
            return cls(year, week)
        except ValueError as error:
            raise ValueError(f"Die Kalenderwoche {text} gibt es nicht.") from error

    @classmethod
    def containing(cls, day: date) -> "ReportWeek":
        """Die Kalenderwoche, in der `day` liegt."""
        iso = day.isocalendar()
        return cls(iso.year, iso.week)

    @property
    def start(self) -> date:
        return date.fromisocalendar(self.year, self.week, 1)

    @property
    def end(self) -> date:
        return self.start + timedelta(days=7)

    @property
    def last_day(self) -> date:
        """Der Sonntag der Woche (für die Anzeige)."""
        return self.end - timedelta(days=1)

    @property
    def label(self) -> str:
        return f"{self.year}-W{self.week:02d}"
