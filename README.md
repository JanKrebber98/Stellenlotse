# Stellenlotse

## Voraussetzungen

- [Docker](https://www.docker.com/) inkl. Docker Compose

## Setup

1. Umgebungsvariablen anlegen:

   ```bash
   cp .env.example .env
   ```

   Danach in `.env` ein sicheres Passwort setzen.

2. Datenbank starten:

   ```bash
   docker compose up -d
   ```

   PostgreSQL 18 ist anschließend unter `localhost:5432` erreichbar.

3. Datenbank stoppen:

   ```bash
   docker compose down
   ```

   Mit `docker compose down -v` wird zusätzlich das Daten-Volume gelöscht.

## Teilprojekte

| Ordner | Inhalt |
|---|---|
| [`db/`](db/) | Schema (`schema.sql`), Testdaten (`test_data.sql`) und Auswertungsabfragen (`queries.sql`) |
| [`job_search/`](job_search/README.md) | Python-Tool, das Stellen aus der Jobsuche-API der Arbeitsagentur in die Datenbank lädt |
| [`reporting/`](reporting/README.md) | Python-Skript, das einen Wochenreport als Markdown erzeugt |
| [`api/`](api/README.md) | REST-API (Java 21, Spring Boot) für Firmen, Bewerbungen, Stellensuche und Webhook-Empfang |
| [`frontend-vanilla/`](frontend-vanilla/README.md) | Browser-Oberfläche ohne Framework (HTML, CSS, JavaScript) für die API |
| [`frontend-vue/`](frontend-vue/README.md) | Dieselbe Oberfläche mit Vue 3, Vue Router und Pinia, inklusive Vergleich der beiden Ansätze |
| [`mock-service/`](mock-service/README.md) | Absichtlich unzuverlässiger Dienst, an den die API Webhooks weiterleitet (Docker) |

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
