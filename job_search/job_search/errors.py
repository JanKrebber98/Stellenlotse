"""Eigene Fehlerklassen, damit die CLI verständliche Meldungen ausgeben kann."""


class JobSearchError(Exception):
    """Basisklasse für alle erwarteten Fehler in diesem Projekt."""


class ConfigError(JobSearchError):
    """Konfiguration fehlt oder ist unvollständig (z. B. Variable in der .env)."""


class ChannelNotFoundError(JobSearchError):
    """Der Kanal (z. B. "Arbeitsagentur") existiert nicht in der Tabelle channel."""
