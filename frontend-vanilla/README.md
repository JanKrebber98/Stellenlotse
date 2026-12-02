# frontend-vanilla – Oberfläche ohne Framework

Browser-Oberfläche für die [REST-API](../api/README.md): gefundene Stellen durchsuchen, per Klick eine Bewerbung anlegen und Bewerbungen verwalten. Nur HTML, CSS und JavaScript, ohne Framework und ohne Build-Tool.

## Starten

1. Datenbank und API laufen (siehe [api/README.md](../api/README.md)):
   ```powershell
   cd C:\Users\krebb\dev\Stellenlotse\api
   .\mvnw.cmd spring-boot:run
   ```
2. In einem zweiten Terminal das Frontend ausliefern:
   ```powershell
   cd C:\Users\krebb\dev\Stellenlotse\frontend-vanilla
   python -m http.server 5500
   ```
3. Im Browser <http://localhost:5500> öffnen.

Per Doppelklick auf `index.html` (`file://`) funktioniert es nicht: Browser laden ES-Module (`<script type="module">`) nur über `http://`. Die API erlaubt per CORS nur `http://localhost:5500` und `http://127.0.0.1:5500` (`cors.allowed-origins` in `api/src/main/resources/application.properties`).

## Funktionen

| Bereich | Was |
|---|---|
| **Stellen** | Suche nach Begriff und Ort, Filter Kanal und Kategorie (Dropdowns aus `/channels`, `/role-categories`), „nur noch nicht beworben“, Seiten blättern, Link zur Stellenanzeige (ohne gespeicherte URL: „Anzeige suchen“ als Websuche nach Titel, Firma und Kanal), Anzahl Bewerbungen je Stelle |
| | Button „Bewerbung anlegen“ → Bewerbung mit Status `planned` (Button während der Anfrage gesperrt, kein Doppelklick) |
| **Bewerbungen** | Liste mit Statusfilter, Status direkt in der Zeile ändern, Bearbeiten-Dialog (Status, Daten, Notizen), Löschen mit Rückfrage |
| **Zustände** | Ladeanzeige mit Spinner, Fehlerbox mit „Erneut versuchen“, Leerzustand („Keine Stellen gefunden“), Rückmeldung unten rechts |
| **Validierung** | Clientseitig dieselben Regeln wie die API: `appliedAt` Pflicht außer bei `planned`, Antwort nicht vor Bewerbung, Notizen max. 2000 Zeichen. Fehler der API (`fieldErrors`) erscheinen unter dem jeweiligen Feld. |

Wird der Status in der Liste auf z. B. „beworben“ gesetzt, obwohl kein Bewerbungsdatum existiert, öffnet sich das Formular mit heutigem Datum zum Prüfen, statt einen Fehler zu zeigen.

## Aufbau

```
frontend-vanilla/
├── index.html          Grundgerüst: Tabs, Filter, Tabellen-Container, <dialog> für das Formular
├── css/styles.css      Layout, Zustände (Spinner, Fehler, leer), Dunkelmodus über prefers-color-scheme
├── js/
│   ├── main.js         Einstieg: Dropdown-Werte laden, Tabs umschalten
│   ├── jobs.js         Ansicht Stellen
│   ├── applications.js Ansicht Bewerbungen + Bearbeiten-Dialog
│   ├── api.js          fetch-Wrapper, ApiError, alle Endpunkte (ohne DOM, testbar)
│   ├── validation.js   Regeln für Bewerbungen (ohne DOM, testbar)
│   ├── labels.js       Anzeige-Texte (Status auf Deutsch, Datum TT.MM.JJJJ)
│   ├── links.js        Link zur Anzeige oder Websuche als Ersatz (ohne DOM, testbar)
│   ├── dom.js          el()-Helfer, Lade-/Fehler-/Leerzustand, Toast
│   └── config.js       API-Adresse, Seitengröße
└── tests/              Tests für api.js, validation.js, labels.js und links.js mit node --test
```

## Designentscheidungen

- **Kein `innerHTML` mit Daten:** Alles aus der API landet per `textContent` bzw. Textknoten im DOM (Helfer `el()`). Ein Firmenname mit `<script>` bleibt harmloser Text (Schutz vor XSS).
- **ES-Module statt einer großen Datei:** Jede Datei hat eine Aufgabe; Logik ohne DOM (`api.js`, `validation.js`) lässt sich mit Node testen.
- **Ein zentraler `fetch`-Wrapper:** `fetch` wirft nur bei Netzwerkfehlern. `request()` prüft zusätzlich den HTTP-Status und macht aus jeder Fehlerantwort einen `ApiError` mit Meldung und Feldfehlern aus dem Fehlerformat der API.
- **Veraltete Antworten verwerfen:** Bei schnellen Filterwechseln zählt eine Nummer die Suchanfragen mit; eine ältere Antwort, die nach einer neueren ankommt, wird ignoriert.
- **Clientseitige Validierung ist Komfort, kein Schutz:** Die API prüft dieselben Regeln noch einmal.
- **Barrierefreiheit:** echte `<label>`, `role="tab"` mit Pfeiltasten, `aria-live` für Lade- und Fehlermeldungen, `aria-invalid` an fehlerhaften Feldern, sichtbarer Tastaturfokus, natives `<dialog>`.

## Tests

```powershell
cd frontend-vanilla
node --test tests/
```

20 Tests, ohne Zusatzpakete (eingebauter Test-Runner von Node). `package.json` enthält keine Abhängigkeiten; sie sorgt nur dafür, dass Node die Dateien als ES-Module lädt. `fetch` wird in den Tests durch eine Fälschung ersetzt.
