import json
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pytest

FIXTURES_DIR = Path(__file__).parent / "fixtures"


@pytest.fixture
def load_fixture() -> Callable[[str], dict[str, Any]]:
    """Gibt eine Funktion zurück, die eine JSON-Datei aus tests/fixtures lädt."""

    def load(name: str) -> dict[str, Any]:
        with open(FIXTURES_DIR / name, encoding="utf-8") as file:
            return json.load(file)

    return load
