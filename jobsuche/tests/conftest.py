import json
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pytest

FIXTURES = Path(__file__).parent / "fixtures"


@pytest.fixture
def lade_fixture() -> Callable[[str], dict[str, Any]]:
    """Gibt eine Funktion zurück, die eine JSON-Datei aus tests/fixtures lädt."""

    def laden(name: str) -> dict[str, Any]:
        with open(FIXTURES / name, encoding="utf-8") as datei:
            return json.load(datei)

    return laden
