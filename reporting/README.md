# weekly_report – Wochenreport

Python-Skript, das Kennzahlen aus der Datenbank des Bewerbungs-Trackers zieht und einen Wochenreport als Markdown-Datei schreibt: abgeschickte Bewerbungen, Antworten, Rücklaufquote pro Kanal, Bewerbungen zum Nachfassen, neu gefundene Stellen und eine Status-Übersicht.

```
> python -m weekly_report --week 2026-W48
Report für 2026-W48 gespeichert: C:\...\Stellenlotse\reports\report-2026-W48.md
```

## Voraussetzungen

- Python 3.11 oder neuer (entwickelt mit 3.14)
- Laufende Datenbank aus dem Hauptprojekt (siehe [README im Repo-Wurzelordner](../README.md)) mit geladenem Schema
- Zugangsdaten in der `.env` im Repo-Wurzelordner (`POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB`, optional `POSTGRES_HOST`, `POSTGRES_PORT`)

## Einrichtung

Im Ordner `reporting/` (PowerShell):

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
```

## Aufruf

```powershell
python -m weekly_report                      # laufende Woche
python -m weekly_report --week 2026-W48      # bestimmte Kalenderwoche
python -m weekly_report --stdout             # nur im Terminal anzeigen
python -m weekly_report --output-dir C:\tmp  # anderer Zielordner
```

| Argument | Bedeutung |
|---|---|
| `--week JJJJ-Www` | ISO-Kalenderwoche, z. B. `2026-W48` (Standard: laufende Woche) |
| `--output-dir ORDNER` | Zielordner (Standard: `reports/` im Repo-Wurzelordner, wird bei Bedarf angelegt) |
| `--stdout` | Report nur ausgeben, keine Datei schreiben |

Die Datei heißt `report-JJJJ-Www.md`. **`reports/` ist per `.gitignore` ausgeschlossen**, weil die Reports echte Bewerbungsdaten enthalten.

Exit-Codes: `0` ok, `1` erwarteter Fehler (z. B. Datenbank nicht erreichbar, Datei nicht schreibbar), `2` falsche Argumente (z. B. `--week 2026-48`), `130` mit Strg+C abgebrochen.

## Inhalt des Reports

| Abschnitt | Grundlage |
|---|---|
| Überblick | Anzahlen aus den folgenden Abschnitten |
| Bewerbungen dieser Woche | `applied_at` in der Woche |
| Erhaltene Antworten | `response_at` in der Woche |
| Rücklaufquote pro Kanal | alle bis Ende der Woche abgeschickten Bewerbungen (wie Abfrage 1 in `db/queries.sql`) |
| Nachfassen: offen seit mehr als 14 Tagen | Status `applied`, älter als 14 Tage am Stichtag (wie Abfrage 2) |
| Neu gefundene Stellen | `job.created_at` in der Woche, z. B. Stellen aus `job_search` |
| Status aller Bewerbungen | Anzahl je Status, auch 0 (wie Abfrage 9) |

## Aufbau

```
reporting/
├── weekly_report/
│   ├── __main__.py   # macht "python -m weekly_report" möglich
│   ├── cli.py        # argparse, Datei schreiben, Fehlermeldungen
│   ├── period.py     # ReportWeek: ISO-Kalenderwoche, Start/Ende
│   ├── metrics.py    # je Kennzahl eine Funktion + build_report
│   ├── markdown.py   # WeeklyReport -> Markdown-Text (ohne Datenbank)
│   ├── db.py         # Verbindung aus .env, Zeitzone Europe/Berlin
│   └── errors.py     # ReportError und Unterklassen
└── tests/
```

Ablauf: `cli.py` bestimmt die Woche → `build_report` ruft die Kennzahl-Funktionen auf → `render_report` macht Markdown daraus → Datei schreiben.

## Designentscheidungen

- **Zeitraum als Parameter statt `current_date`:** Die Abfragen aus `db/queries.sql` rechnen mit `current_date`. Hier kommt der Zeitraum als `%s`-Parameter hinein. So lassen sich auch vergangene Wochen auswerten, und es wird nie ein Wert in den SQL-String kopiert.
- **Woche als halboffenes Intervall:** `>= Montag AND < nächster Montag`. Damit zählt der ganze Sonntag mit, auch Zeitstempel kurz vor Mitternacht.
- **Zeitzone `Europe/Berlin`:** `job.created_at` ist ein Zeitstempel. Die Verbindung rechnet in deutscher Zeit, sonst würde eine Stelle vom Montag 00:30 in UTC noch zum Sonntag der Vorwoche zählen. Ein Test prüft genau diesen Fall.
- **Stichtag für „offen seit X Tagen“:** der Sonntag der Woche, bei der laufenden Woche höchstens heute. So ist der Report einer vergangenen Woche reproduzierbar.
- **Daten und Darstellung getrennt:** `metrics.py` liefert Dataclasses, `markdown.py` macht daraus Text. Die Darstellung lässt sich so ohne Datenbank testen.
- **Markdown sicher:** `|` in Firmennamen oder Titeln wird maskiert, sonst würde die Tabelle verrutschen.
- **Eigenes Paket statt Import aus `job_search`:** Die Verbindungslogik ist bewusst kopiert (wenige Zeilen). Die beiden Tools bleiben dadurch unabhängig voneinander installierbar.

## Tests

```powershell
python -m pytest -v
```

35 Tests:

| Datei | Prüft | Braucht |
|---|---|---|
| `test_period.py` | Wochen-Format, Start/Ende, Jahreswechsel, Woche 53 | – |
| `test_markdown.py` | Überschriften, deutsche Datums- und Prozentformate, leere Abschnitte, Maskierung | – |
| `test_cli.py` | Standardwoche, `--week`, `--stdout`, Zielordner, Fehlermeldungen (DB ersetzt) | – |
| `test_metrics.py` | alle Kennzahlen mit festen Testdaten in der Woche 2025-W10, Zeitzone, Stichtag | laufende Datenbank |

Die DB-Tests legen eine eigene Datenbank `stellenlotse_report_test` an (Schema + `test_data.sql` + feste Bewerbungen und Stellen mit Datum in 2025-W10) und löschen sie danach wieder. Die echte Datenbank bleibt unberührt. Läuft keine Datenbank, werden diese Tests übersprungen.
