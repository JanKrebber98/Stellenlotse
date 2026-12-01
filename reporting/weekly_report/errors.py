"""Eigene Fehlerklassen, damit die CLI verständliche Meldungen ausgeben kann."""


class ReportError(Exception):
    """Basisklasse für alle erwarteten Fehler beim Erstellen des Reports."""


class ConfigError(ReportError):
    """Konfiguration fehlt oder ist unvollständig (z. B. Variable in der .env)."""


class DatabaseError(ReportError):
    """Die Datenbank ist nicht erreichbar oder lehnt die Anmeldung ab."""


class OutputError(ReportError):
    """Die Report-Datei konnte nicht geschrieben werden."""
