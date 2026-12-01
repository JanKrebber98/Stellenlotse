import csv
from pathlib import Path

import pytest

from job_search.csv_export import COLUMNS, write_jobs_csv
from job_search.errors import ExportError
from job_search.models import Job

JOBS = [
    Job("REF-1", "Java Entwickler", "Müller & Söhne GmbH", "Köln", "https://example.org/REF-1"),
    Job("REF-2", "Entwickler; Python", "Firma B", None, "https://example.org/REF-2"),
]


def read_rows(path: Path) -> list[list[str]]:
    """Liest die CSV so ein, wie Excel sie sehen würde (Semikolon, UTF-8 mit BOM)."""
    with path.open(encoding="utf-8-sig", newline="") as file:
        return list(csv.reader(file, delimiter=";"))


def test_writes_header_and_rows(tmp_path: Path) -> None:
    path = tmp_path / "stellen.csv"

    count = write_jobs_csv(JOBS, path)

    assert count == 2
    rows = read_rows(path)
    assert rows[0] == COLUMNS
    assert rows[1] == ["REF-1", "Java Entwickler", "Müller & Söhne GmbH", "Köln", "https://example.org/REF-1"]


def test_missing_location_is_empty_cell(tmp_path: Path) -> None:
    path = tmp_path / "stellen.csv"

    write_jobs_csv(JOBS, path)

    assert read_rows(path)[2][3] == ""


def test_semicolon_in_title_is_quoted(tmp_path: Path) -> None:
    # Ein ; im Titel darf die Spalten nicht verschieben: das csv-Modul setzt Anführungszeichen
    path = tmp_path / "stellen.csv"

    write_jobs_csv(JOBS, path)

    assert read_rows(path)[2][1] == "Entwickler; Python"
    assert '"Entwickler; Python"' in path.read_text(encoding="utf-8-sig")


def test_file_starts_with_bom_for_excel(tmp_path: Path) -> None:
    path = tmp_path / "stellen.csv"

    write_jobs_csv(JOBS, path)

    # EF BB BF = UTF-8-BOM, daran erkennt Excel die Kodierung und zeigt Umlaute richtig
    assert path.read_bytes().startswith(b"\xef\xbb\xbf")


def test_no_jobs_writes_only_header(tmp_path: Path) -> None:
    path = tmp_path / "leer.csv"

    assert write_jobs_csv([], path) == 0
    assert read_rows(path) == [COLUMNS]


def test_missing_folder_raises_export_error(tmp_path: Path) -> None:
    path = tmp_path / "gibt_es_nicht" / "stellen.csv"

    with pytest.raises(ExportError, match="Ordner"):
        write_jobs_csv(JOBS, path)
