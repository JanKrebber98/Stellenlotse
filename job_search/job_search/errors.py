"""Eigene Fehlerklassen, damit die CLI verständliche Meldungen ausgeben kann."""


class JobSearchError(Exception):
    """Basisklasse für alle erwarteten Fehler in diesem Projekt."""


class ConfigError(JobSearchError):
    """Konfiguration fehlt oder ist unvollständig (z. B. Variable in der .env)."""


class ChannelNotFoundError(JobSearchError):
    """Der Kanal (z. B. "Arbeitsagentur") existiert nicht in der Tabelle channel."""


class ApiError(JobSearchError):
    """Die Jobsuche-API ist nicht erreichbar, zu langsam oder meldet einen Fehler."""


class ApiFormatError(ApiError):
    """Die Antwort der API hat nicht das erwartete Format (z. B. Feld fehlt)."""


class DatabaseError(JobSearchError):
    """Die Datenbank ist nicht erreichbar oder lehnt die Anmeldung ab."""


class ExportError(JobSearchError):
    """Die CSV-Datei konnte nicht geschrieben werden (Ordner fehlt, Datei gesperrt …)."""
