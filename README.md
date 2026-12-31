# Stellenlotse

Ein Bewerbungs-Tracker, gebaut als Lernprojekt von der Datenbank bis zur Oberfläche: Stellen automatisch aus der Jobbörse der Arbeitsagentur holen, Bewerbungen verwalten, Wochenreports erzeugen und Bewerbungen per Webhook entgegennehmen.

Jedes Teilprojekt baut auf dem vorherigen auf und ist über einen eigenen Pull Request ins Repo gekommen. Die Teilprojekte sind bewusst unterschiedlich gebaut: SQL, Python, Java/Spring Boot, JavaScript ohne Framework und Vue.js.

## Funktionen

- **Stellen finden:** Ein Kommandozeilen-Tool fragt die Jobsuche-API der Arbeitsagentur ab, blättert durch alle Ergebnisseiten und speichert die Stellen ohne Dubletten.
- **Bewerbungen verwalten:** Eine REST-API und zwei Oberflächen zum Durchsuchen der Stellen, zum Anlegen von Bewerbungen per Klick (in der Vue-Oberfläche auch von Hand für Stellen aus anderen Quellen) und zum Ändern des Status (geplant → beworben → Gespräch → Absage/Angebot).
- **Auswerten:** zehn SQL-Abfragen, etwa Rücklaufquote pro Kanal und Bewerbungen ohne Antwort seit mehr als 14 Tagen, dazu ein Wochenreport als Markdown-Datei.
- **Integration:** Ein Webhook-Endpunkt nimmt Bewerbungen von außen an, prüft und speichert sie und leitet sie mit Retry und Backoff an einen absichtlich unzuverlässigen Dienst weiter.

## Architektur

```mermaid
flowchart LR
    BA["Jobbörse der<br/>Arbeitsagentur"] -->|REST| JS["job_search<br/>(Python CLI)"]
    JS -->|SQL| DB[("PostgreSQL 18<br/>(Docker)")]
    RP["reporting<br/>(Python)"] -->|SQL| DB
    RP --> MD["reports/*.md"]

    FV["frontend-vanilla<br/>(HTML/CSS/JS)"] -->|"HTTP + CORS"| API
    FU["frontend-vue<br/>(Vue 3)"] -->|"HTTP über Vite-Proxy"| API
    EXT["externer Absender"] -->|"Webhook + Token"| API

    API["api<br/>(Spring Boot)"] -->|"SQL (JdbcClient)"| DB
    API -->|"Weiterleitung mit Retry"| MOCK["mock-service<br/>(Python, Docker)"]
```

Alle Teile nutzen dieselbe Datenbank und dasselbe Schema aus [`db/schema.sql`](db/schema.sql). Die Zugangsdaten stehen in einer gemeinsamen `.env`, nie im Code.

## Tech-Stack

| Bereich | Technik |
|---|---|
| Datenbank | PostgreSQL 18 in Docker Compose, eigenes Schema mit ENUMs, CHECK-Constraints und Indizes |
| Datenabruf und Auswertung | Python 3.14, `requests`, `psycopg 3`, `argparse`, `pytest` |
| Backend | Java 21, Spring Boot 4 (Spring MVC, `JdbcClient`, Bean Validation), springdoc/OpenAPI, JUnit 5, Mockito, Testcontainers |
| Frontend | HTML, CSS, JavaScript (ES-Module, ohne Build-Tool) und Vue 3 mit Vue Router, Pinia, Vite und Vitest |
| Mock-Dienst | Python-Standardbibliothek in einem Docker-Container |

## Teilprojekte

| Ordner | Inhalt |
|---|---|
| [`db/`](db/) | Schema (`schema.sql`), Testdaten (`test_data.sql`), zehn Auswertungsabfragen (`queries.sql`), Migrationen |
| [`job_search/`](job_search/README.md) | Python-Tool, das Stellen aus der Jobsuche-API der Arbeitsagentur in die Datenbank lädt, optional als CSV |
| [`reporting/`](reporting/README.md) | Python-Skript, das einen Wochenreport als Markdown erzeugt |
| [`api/`](api/README.md) | REST-API für Firmen, Bewerbungen, Stellensuche und Webhook-Empfang, mit Swagger UI |
| [`frontend-vanilla/`](frontend-vanilla/README.md) | Browser-Oberfläche ohne Framework |
| [`frontend-vue/`](frontend-vue/README.md) | Dieselbe Oberfläche mit Vue, inklusive Vergleich der beiden Ansätze |
| [`mock-service/`](mock-service/README.md) | Absichtlich unzuverlässiger Dienst, an den die API Webhooks weiterleitet |

Jeder Ordner hat eine eigene README mit Details, Designentscheidungen und Tests.

## Schnellstart

Die Befehle sind für Windows PowerShell geschrieben und werden im Repo-Wurzelordner ausgeführt. Unter macOS und Linux funktionieren sie genauso, nur ohne `cmd /c "…"` drumherum.

### Voraussetzungen

- [Docker](https://www.docker.com/) inklusive Docker Compose
- JDK 21, z. B. Eclipse Temurin. Maven ist nicht nötig, die API bringt den Maven Wrapper mit.
- Node.js 22.18 oder neuer (für `frontend-vue`)
- Python 3.11 oder neuer (für `job_search`, `reporting` und das Ausliefern von `frontend-vanilla`)

### 1. Datenbank einrichten (einmalig)

```powershell
Copy-Item .env.example .env
# In .env ein sicheres Passwort und einen WEBHOOK_TOKEN eintragen

docker compose up -d
cmd /c "docker compose exec -T db psql -U <user> -d <datenbank> < db\schema.sql"
cmd /c "docker compose exec -T db psql -U <user> -d <datenbank> < db\test_data.sql"
```

`<user>` und `<datenbank>` sind die Werte von `POSTGRES_USER` und `POSTGRES_DB` aus der `.env`. Die SQL-Dateien werden mit `cmd /c "… < datei.sql"` geladen und nicht mit `Get-Content | docker`: Windows PowerShell 5.1 würde die Umlaute dabei kaputt machen (aus `Köln` wird `K??ln`).

### Alles auf einmal starten (Windows)

Wenn die Datenbank eingerichtet ist, startet ein Doppelklick auf `start-all.cmd` alles: Docker Desktop, Datenbank, Mock-Service, API und Vue-Oberfläche. Außerdem holt es neue Stellen von der Arbeitsagentur, mit den Suchen aus `job_search\searches.txt` (siehe [job_search](job_search/README.md#mehrere-suchen-auf-einmal)). Danach öffnet sich der Browser. Im Terminal geht es mit:

```powershell
.\start-all.ps1
```

Was schon läuft, wird übersprungen. API, Oberfläche und Stellensuche laufen in eigenen Fenstern; API und Oberfläche werden dort mit Strg+C beendet. Mit `-NoJobSearch` startet alles ohne Stellensuche, mit `-NoBrowser` ohne Browser. Die Schritte 2 und 3 zeigen denselben Start von Hand.

### 2. API starten

```powershell
cd api
.\mvnw.cmd spring-boot:run
```

Die API läuft unter <http://localhost:8080>. Die Swagger UI mit allen Endpunkten zum Ausprobieren liegt unter <http://localhost:8080/swagger-ui.html>.

### 3. Oberfläche starten (zweites Terminal)

```powershell
cd frontend-vue
npm install
npm run dev
```

Danach <http://localhost:5173> im Browser öffnen. Die Variante ohne Framework startest du mit `cd frontend-vanilla` und `python -m http.server 5500`, sie läuft unter <http://localhost:5500>.

### Optional

```powershell
# Echte Stellen der Arbeitsagentur laden (in job_search\, venv aktiv, siehe dortige README)
python -m job_search "Java Entwickler" --location Köln --radius 25

# Wochenreport erzeugen (in reporting\, venv aktiv)
python -m weekly_report --week 2026-W50

# Mock-Service für die Webhook-Weiterleitung
docker compose up -d mock-service
```

## Tests

| Teilprojekt | Befehl | Tests | Braucht |
|---|---|---|---|
| `api` | `.\mvnw.cmd test` | 102 (Unit + Integration) | Docker (Testcontainers startet ein eigenes PostgreSQL) |
| `job_search` | `python -m pytest` | 50 | Docker für die DB-Tests, sonst werden sie übersprungen |
| `reporting` | `python -m pytest` | 35 | Docker für die DB-Tests, sonst werden sie übersprungen |
| `frontend-vanilla` | `node --test tests/` | 20 | – |
| `frontend-vue` | `npm run test:unit -- --run` | 30 | – |

Kein Test benutzt die echte Datenbank. Die Integrationstests legen eigene Wegwerf-Datenbanken an und laden dafür dieselben Dateien `schema.sql` und `test_data.sql` wie die echte Datenbank.

## Datenmodell

```mermaid
erDiagram
    company ||--o{ job : "bietet an"
    company ||--o{ contact : "hat"
    channel |o--o{ job : "veröffentlicht"
    role_category |o--o{ job : "kategorisiert"
    job ||--o{ application : "erhält"
    contact |o--o{ application : "betreut"
    application |o--o{ webhook_event : "entstand aus"

    company {
        bigint id PK
        text name UK
        text address
        text website
        timestamptz created_at
        timestamptz updated_at
    }
    channel {
        bigint id PK
        text name UK
        timestamptz created_at
        timestamptz updated_at
    }
    role_category {
        bigint id PK
        text name UK
        timestamptz created_at
        timestamptz updated_at
    }
    job {
        bigint id PK
        bigint company_id FK
        bigint channel_id FK "optional"
        bigint role_category_id FK "optional"
        text title
        text description
        text location
        text url
        text reference_number UK
        timestamptz created_at
        timestamptz updated_at
    }
    contact {
        bigint id PK
        bigint company_id FK
        text name
        text email
        text phone
        timestamptz created_at
        timestamptz updated_at
    }
    application {
        bigint id PK
        bigint job_id FK
        bigint contact_id FK "optional"
        date applied_at "Pflicht außer bei planned"
        application_status status "planned, applied, interview, rejected, offer"
        date response_at
        text notes
        timestamptz created_at
        timestamptz updated_at
    }
    webhook_event {
        bigint id PK
        uuid event_id UK
        jsonb payload
        bigint application_id FK "optional"
        forward_status forward_status "pending, forwarded, failed"
        integer forward_attempts
        text last_error
        timestamptz received_at
        timestamptz forwarded_at
    }
```

**Wichtigste Entscheidungen im Schema:**
- **Der Kanal gehört zur Stelle, nicht zur Bewerbung.** Er beschreibt, wo die Stelle ausgeschrieben ist.
- **Fester Prozessablauf als ENUM, erweiterbare Listen als Tabellen.** `application_status` ist ein ENUM, `channel` und `role_category` sind eigene Tabellen.
- **CHECK-Constraints** erzwingen ein Bewerbungsdatum außer beim Status `planned`, und eine Antwort darf nicht vor der Bewerbung liegen.
- **Dubletten werden über die Datenbank verhindert:** `UNIQUE` auf `reference_number`, Firmennamen und Webhook-`event_id`.

## Ausgewählte Designentscheidungen

| Thema | Entscheidung | Details |
|---|---|---|
| Datenzugriff | Eigenes SQL mit Parametern statt ORM; das Schema gehört der Datenbank, kein Framework legt Tabellen an | [api](api/README.md#designentscheidungen) |
| Fehler | Ein einheitliches JSON-Fehlerformat; 400, 404, 409 und 401 mit Feldfehlern statt Stacktraces | [api](api/README.md#fehlerformat) |
| Idempotenz | Doppelte Stellen und doppelte Webhooks werden per `ON CONFLICT` erkannt, auch bei gleichzeitigen Anfragen | [job_search](job_search/README.md#designentscheidungen), [api](api/README.md#webhooks) |
| Resilienz | Weiterleitung erst nach dem Commit, asynchron, mit Retry nur bei vorübergehenden Fehlern (1 s / 2 s / 4 s) | [api](api/README.md#webhooks) |
| Sicherheit | Prepared Statements überall, Token-Vergleich in konstanter Zeit, keine Daten per `innerHTML`, CORS nur für bekannte Origins | Teilprojekt-READMEs |
| Zeit | Wochenreport rechnet in `Europe/Berlin` mit halboffenen Intervallen; ein Test schlägt mit UTC nachweislich fehl | [reporting](reporting/README.md#designentscheidungen) |
| Frontend | Dieselbe Oberfläche zweimal gebaut, mit und ohne Framework, und in einer Tabelle verglichen | [frontend-vue](frontend-vue/README.md) |
