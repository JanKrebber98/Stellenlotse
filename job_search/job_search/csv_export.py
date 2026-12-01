"""Export der gefundenen Stellen als CSV-Datei, z. B. zum Öffnen in Excel."""

import csv
from collections.abc import Iterable
from pathlib import Path

from job_search.errors import ExportError
from job_search.models import Job

# Spaltenreihenfolge in der Datei (Kopfzeile = Feldnamen von Job)
COLUMNS = ["reference_number", "title", "company", "location", "url"]

# Deutsches Excel erwartet Semikolon als Trenner (Komma ist dort das Dezimalzeichen)
DELIMITER = ";"

# "utf-8-sig" schreibt eine BOM an den Dateianfang. Ohne sie zeigt Excel unter
# Windows Umlaute falsch an ("KÃ¶ln" statt "Köln").
ENCODING = "utf-8-sig"


def write_jobs_csv(jobs: Iterable[Job], path: Path) -> int:
    """Schreibt die Stellen als CSV nach `path` und gibt die Anzahl der Zeilen zurück.

    Eine vorhandene Datei wird überschrieben. Fehlt der Ordner oder ist die
    Datei z. B. in Excel geöffnet, gibt es einen ExportError mit Hinweis.
    """
    try:
        # newline="" ist Pflicht beim csv-Modul, sonst entstehen unter Windows Leerzeilen
        with path.open("w", encoding=ENCODING, newline="") as file:
            writer = csv.writer(file, delimiter=DELIMITER)
            writer.writerow(COLUMNS)
            count = 0
            for job in jobs:
                writer.writerow(
                    [job.reference_number, job.title, job.company, job.location or "", job.url]
                )
                count += 1
    except FileNotFoundError as error:
        raise ExportError(f"Ordner für die CSV-Datei existiert nicht: {path.parent}") from error
    except PermissionError as error:
        raise ExportError(
            f"Keine Schreibrechte für {path}. Ist die Datei noch in Excel geöffnet?"
        ) from error
    except OSError as error:
        raise ExportError(f"CSV-Datei {path} konnte nicht geschrieben werden: {error}") from error
    return count
