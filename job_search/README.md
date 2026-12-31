# job_search – Jobsuche-API-Client

Kommandozeilen-Tool in Python, das die Jobbörse der Bundesagentur für Arbeit nach Suchbegriff und Ort abfragt, alle Ergebnisseiten durchläuft und die Stellen in die Tabelle `job` des Bewerbungs-Trackers schreibt. Doppelte Stellen werden über die Referenznummer erkannt, optional entsteht zusätzlich eine CSV-Datei für Excel.

```
> python -m job_search "Java Entwickler" --location Köln --radius 10
14 Stellen gefunden: 12 neu gespeichert, 2 schon vorhanden.
```

## Voraussetzungen

- Python 3.11 oder neuer (entwickelt mit 3.14)
- Laufende Datenbank aus dem Hauptprojekt (siehe [README im Repo-Wurzelordner](../README.md)) mit geladenem Schema und Testdaten. Die Testdaten legen den Kanal „Arbeitsagentur“ an, den das Tool braucht.

## Einrichtung

Alle Befehle für PowerShell, ausgeführt im Ordner `job_search/`.

```powershell
# Virtuelle Umgebung anlegen und aktivieren
python -m venv .venv
.\.venv\Scripts\Activate.ps1

# Abhängigkeiten installieren
pip install -r requirements.txt
```

Datenbank starten und Schema laden (einmalig, im Repo-Wurzelordner):

```powershell
docker compose up -d
cmd /c "docker compose exec -T db psql -U <user> -d <datenbank> < db\schema.sql"
cmd /c "docker compose exec -T db psql -U <user> -d <datenbank> < db\test_data.sql"
```

**Wichtig:** Die SQL-Dateien mit `cmd /c "… < datei.sql"` laden, nicht mit `Get-Content … | docker …`. Windows PowerShell 5.1 gibt den Text sonst je nach `$OutputEncoding` als ASCII weiter, und aus `Köln` wird `K??ln`.

Die Zugangsdaten liest das Tool aus der `.env` im Repo-Wurzelordner (`POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB`, optional `POSTGRES_HOST` und `POSTGRES_PORT`). Im Code stehen keine Passwörter.

## Aufruf

```powershell
# Suchen und in der Datenbank speichern
python -m job_search "Java Entwickler" --location Köln --radius 25

# Testlauf: nur anzeigen, nichts speichern
python -m job_search "Java Entwickler" --location Köln --dry-run

# Zusätzlich als CSV exportieren (funktioniert auch mit --dry-run)
python -m job_search "Java Entwickler" --location Köln --csv stellen.csv
```

| Argument | Bedeutung |
|---|---|
| `query` | Suchbegriff, mit Leerzeichen in Anführungszeichen |
| `--location` | Ort, um den herum gesucht wird (Pflicht) |
| `--radius` | Umkreis in Kilometern (Standard: 100) |
| `--dry-run` | Stellen nur abrufen und anzeigen, nichts in der Datenbank speichern |
| `--csv DATEI` | Stellen zusätzlich als CSV speichern (Trenner `;`, UTF-8 mit BOM für Excel) |

`python -m job_search --help` zeigt die Hilfe.

### Mehrere Suchen auf einmal

`run-searches.ps1` arbeitet alle Suchen aus `searches.txt` nacheinander ab. Das passiert auch automatisch bei jedem Start über `start-all.cmd` im Repo-Wurzelordner, in einem eigenen Fenster.

```powershell
Copy-Item searches.example.txt searches.txt   # einmalig, dann eigene Suchen eintragen
.\run-searches.ps1
```

Eine Suche pro Zeile im Format `Suchbegriff; Ort; Umkreis in km`, Zeilen mit `#` werden übersprungen. `searches.txt` bleibt lokal (`.gitignore`), weil sie verrät, wo und wonach man sucht.

### Fehlermeldungen und Exit-Codes

Erwartete Fehler erscheinen als kurze Meldung statt als Traceback, zum Beispiel:

```
Fehler: Keine Verbindung zur Datenbank 'stellenlotse' auf localhost:5432. Läuft sie? (docker compose up -d)
```

| Exit-Code | Bedeutung |
|---|---|
| 0 | Alles in Ordnung (auch bei 0 Treffern) |
| 1 | Erwarteter Fehler: API nicht erreichbar, Timeout, HTTP-Fehler, geändertes API-Format, Datenbank nicht erreichbar, CSV nicht schreibbar |
| 2 | Falsche Argumente (meldet `argparse`) |
| 130 | Mit Strg+C abgebrochen |

## Aufbau

```
job_search/
├── job_search/
│   ├── __main__.py     # macht "python -m job_search" möglich
│   ├── cli.py          # argparse, Ablauf, Fehlermeldungen
│   ├── api_client.py   # fetch_page (eine Seite), fetch_all_jobs (Paging)
│   ├── models.py       # Dataclass Job, Umwandlung aus dem API-JSON
│   ├── db.py           # Verbindung, Firma finden/anlegen, Stellen speichern
│   ├── csv_export.py   # CSV-Datei schreiben
│   └── errors.py       # eigene Fehlerklassen (JobSearchError und Unterklassen)
└── tests/
    ├── fixtures/       # echte API-Antworten als JSON (Seite 1, Seite 2, leer)
    └── test_*.py
```

Ablauf: `cli.py` → `fetch_all_jobs` holt Seite für Seite → `jobs_from_response` macht daraus `Job`-Objekte → optional `write_jobs_csv` → `save_jobs` schreibt alles in einer Transaktion.

## Designentscheidungen

- **Dubletten über die Referenznummer:** `job.reference_number` ist `UNIQUE`, eingefügt wird mit `ON CONFLICT (reference_number) DO NOTHING`. Ein zweiter Lauf mit denselben Treffern speichert nichts doppelt.
- **Firmen eindeutig:** `company.name` ist `UNIQUE`. `INSERT ... ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name RETURNING id` findet oder legt die Firma in einer einzigen Abfrage an (mit `DO NOTHING` käme bei vorhandener Firma keine `id` zurück).
- **Eine Transaktion pro Lauf:** Scheitert eine Stelle, wird der ganze Lauf zurückgerollt. Es bleibt kein halber Import in der Datenbank.
- **Prepared Statements:** Alle Werte gehen als Parameter (`%s`) an die Datenbank, nie per String-Zusammenbau. Schutz vor SQL-Injection.
- **Paging mit drei Abbruchbedingungen:** Seite nicht voll, `maxErgebnisse` erreicht oder Obergrenze von 100 Seiten (Notbremse gegen Endlosschleifen bei fehlerhaften Antworten).
- **Fehler dort übersetzen, wo sie entstehen:** `api_client`, `models` und `db` wandeln technische Fehler (`requests`, `KeyError`, `psycopg`) in eigene Fehlerklassen um. Die CLI fängt nur diese ab. Echte Programmierfehler zeigen bewusst weiter den Traceback.
- **API-Felder bleiben deutsch:** Der Code ist englisch benannt, die Feld- und Parameternamen der API (`referenznummer`, `was`, `wo`, `umkreis`) bleiben so, wie die API sie vorgibt.
- **CSV für deutsches Excel:** Semikolon als Trenner und UTF-8 mit BOM, sonst landet alles in einer Spalte bzw. Umlaute werden falsch angezeigt.

## Tests

```powershell
python -m pytest -v
```

50 Tests, davon laufen die meisten ohne Internet und ohne Datenbank:

| Datei | Prüft | Braucht |
|---|---|---|
| `test_models.py` | Umwandlung aus den gespeicherten API-Antworten, fehlende Felder | – |
| `test_api_client.py` | Anfrage-Parameter, Paging, Timeout, HTTP-Fehler, kaputtes JSON (`requests.get` per `monkeypatch` ersetzt) | – |
| `test_cli.py` | Argumente, Ausgaben, Exit-Codes, `--dry-run`, `--csv` (API und DB ersetzt) | – |
| `test_csv_export.py` | Inhalt, Trenner, BOM, Sonderzeichen, fehlender Ordner | – |
| `test_db.py` | Speichern, Dubletten, Firmen, Rollback | laufende Datenbank |

Die DB-Tests legen eine eigene Datenbank `stellenlotse_test` an und löschen sie danach wieder. Die echte Datenbank bleibt unberührt. Läuft keine Datenbank, werden diese Tests übersprungen.

## API

Die Jobsuche-API der Bundesagentur für Arbeit ist nicht offiziell dokumentiert. Grundlage ist die Community-Dokumentation unter [github.com/bundesAPI/jobsuche-api](https://github.com/bundesAPI/jobsuche-api).

- Endpunkt: `https://rest.arbeitsagentur.de/jobboerse/jobsuche-service/pc/v6/jobs` (ältere Quellen nennen `v4`, das liefert inzwischen `403`)
- Header: `X-API-Key: jobboerse-jobsuche`
- Parameter: `was`, `wo`, `umkreis` (km), `page` (ab 1), `size`
- Bei 0 Treffern fehlt das Feld `ergebnisliste` in der Antwort ganz.

Ändert sich die API, meldet das Tool das mit einem Hinweis (z. B. „HTTP-Status 403 … API-Version geändert?“ oder „Pflichtfeld 'referenznummer' fehlt …“).
