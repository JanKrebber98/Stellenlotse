# api – REST-API für den Bewerbungs-Tracker

Spring-Boot-Anwendung mit CRUD-Endpunkten für Firmen und Bewerbungen, einer durchsuchbaren Liste der gefundenen Stellen und Werten für Dropdowns. Sie arbeitet direkt auf dem Schema aus [`db/schema.sql`](../db/schema.sql), mit Validierung, sauberen HTTP-Statuscodes und einem einheitlichen Fehlerformat.

- **Java 21, Spring Boot 4.2**, Spring MVC, `JdbcClient` (eigenes SQL, kein JPA)
- **Bean Validation** inklusive eigener Regel für die Datumsfelder einer Bewerbung
- **OpenAPI/Swagger UI** über springdoc
- **Tests:** Unit-Tests (JUnit 5, Mockito) und Integrationstests gegen echtes PostgreSQL mit Testcontainers

## Voraussetzungen

- JDK 21 (z. B. Eclipse Temurin). Maven ist nicht nötig, das Projekt bringt den Maven Wrapper (`mvnw`) mit.
- Laufende Datenbank aus dem Hauptprojekt (siehe [README im Repo-Wurzelordner](../README.md)) mit geladenem Schema und Testdaten
- Für die Integrationstests: Docker (Testcontainers startet ein eigenes PostgreSQL)

## Starten

Im Ordner `api/` (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

Die Zugangsdaten liest die Anwendung aus der `.env` im Repo-Wurzelordner (`POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB`, optional `POSTGRES_HOST`, `POSTGRES_PORT`). Danach läuft sie unter `http://localhost:8080`:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI-Dokument: <http://localhost:8080/v3/api-docs>

## Endpunkte

| Methode | Pfad | Beschreibung | Erfolg |
|---|---|---|---|
| GET | `/companies` | alle Firmen, nach Name sortiert | 200 |
| GET | `/companies/{id}` | eine Firma | 200 |
| POST | `/companies` | Firma anlegen | 201 + `Location` |
| PUT | `/companies/{id}` | Firma ändern | 200 |
| DELETE | `/companies/{id}` | Firma löschen (nur ohne Stellen und Kontakte) | 204 |
| GET | `/applications?status=applied` | alle Bewerbungen, optional nach Status | 200 |
| GET | `/applications/{id}` | eine Bewerbung mit Stelle, Firma und Kontakt | 200 |
| POST | `/applications` | Bewerbung anlegen | 201 + `Location` |
| POST | `/applications/manual` | Bewerbung samt Firma und Stelle anlegen (siehe unten) | 201 + `Location` |
| PUT | `/applications/{id}` | Bewerbung ändern (z. B. Status) | 200 |
| DELETE | `/applications/{id}` | Bewerbung löschen | 204 |
| GET | `/jobs` | Stellen suchen, mit Filtern und Paging (siehe unten) | 200 |
| GET | `/jobs/{id}` | eine Stelle | 200 |
| GET | `/channels` | Kanäle für Dropdowns | 200 |
| GET | `/role-categories` | Rollenkategorien für Dropdowns | 200 |
| GET | `/application-statuses` | Status-Werte in Prozess-Reihenfolge | 200 |
| POST | `/webhooks/applications` | Bewerbung per Webhook melden (siehe unten) | 202 + `Location`, 200 bei Wiederholung |
| GET | `/webhooks/events` | empfangene Webhooks mit Stand der Weiterleitung | 200 |
| GET | `/webhooks/events/{id}` | ein empfangener Webhook | 200 |

### Stellensuche

```
GET /jobs?query=java&location=köln&channelId=4&roleCategoryId=1&notApplied=true&page=0&size=20
```

| Parameter | Bedeutung |
|---|---|
| `query` | Teil von Titel oder Firmenname, Groß-/Kleinschreibung egal |
| `location` | Teil des Orts |
| `channelId`, `roleCategoryId` | nur dieser Kanal bzw. diese Kategorie |
| `notApplied` | `true` = nur Stellen ohne jede Bewerbung |
| `page`, `size` | Seite (ab 0) und Seitengröße (1 bis 100, Standard 20) |

Antwort:

```json
{ "items": [ ... ], "page": 0, "size": 20, "totalItems": 16, "totalPages": 1 }
```

### Beispiel: Bewerbung anlegen

```http
POST /applications
Content-Type: application/json

{ "jobId": 7, "contactId": null, "appliedAt": "2026-12-01", "status": "applied", "notes": "Über Arbeitsagentur" }
```

Regeln (wie die CHECK-Constraints in `db/schema.sql`): `appliedAt` ist Pflicht außer bei Status `planned`, `responseAt` nur zusammen mit `appliedAt` und nicht davor. Ein Kontakt muss zur Firma der Stelle gehören.

### Beispiel: Bewerbung auf eine Stelle, die noch nicht in der Datenbank steht

```http
POST /applications/manual
Content-Type: application/json

{ "companyName": "Neue Firma GmbH", "jobTitle": "Junior Developer", "location": "Köln", "channelId": 4,
  "url": "https://example.com/stelle", "appliedAt": "2026-12-01", "status": "applied", "notes": null }
```

Pflicht sind `companyName`, `jobTitle` und `status`; für die Daten gelten dieselben Regeln wie oben. Firma und Stelle werden gesucht und nur angelegt, wenn es sie noch nicht gibt. Bei einer vorhandenen Stelle werden nur leere Felder ergänzt. Gleicher Titel an einem anderen Ort gilt als neue Stelle. Alles läuft in einer Transaktion.

## Webhooks

Ein externer Absender (z. B. ein Formular) meldet eine abgeschickte Bewerbung:

```http
POST /webhooks/applications
Content-Type: application/json
X-Webhook-Token: <WEBHOOK_TOKEN aus der .env>

{
  "eventId": "2b6f0c1e-7a1d-4c8e-9a51-0d6f3f1b2c3d",
  "companyName": "Neue Firma GmbH",
  "jobTitle": "Java Developer",
  "location": "Köln",
  "channel": "LinkedIn",
  "appliedAt": "2026-12-01",
  "notes": "über das Kontaktformular"
}
```

Ablauf:

1. **Token prüfen** (`X-Webhook-Token`, Vergleich in konstanter Zeit). Fehlt er oder ist er falsch: `401`, es wird nichts gespeichert. Ist in der `.env` kein `WEBHOOK_TOKEN` gesetzt, wird jeder Webhook abgelehnt.
2. **Prüfen:** Pflichtfelder, Längen, `appliedAt` nicht in der Zukunft, Kanal muss existieren. Fehler: `400` mit `fieldErrors`.
3. **Speichern** in einer Transaktion: Webhook in `webhook_event`, Firma und Stelle finden oder anlegen, Bewerbung mit Status `applied` anlegen. Antwort `202 Accepted`, `Location` zeigt auf `/webhooks/events/{id}`.
4. **Weiterleiten** an den [Mock-Service](../mock-service/README.md), nach dem Commit und im Hintergrund. Bei `5xx`, `429`, Timeout oder fehlender Verbindung bis zu 3 Wiederholungen nach 1 s, 2 s und 4 s. Danach `forward_status = failed`. Andere `4xx` werden nicht wiederholt, weil dieselbe Anfrage wieder scheitern würde.

**Idempotenz:** `event_id` ist `UNIQUE`. Kommt derselbe Webhook noch einmal (Absender hat z. B. keine Antwort bekommen und wiederholt), gibt es `200` mit dem vorhandenen Event; es wird nichts doppelt angelegt oder weitergeleitet.

Einstellungen in `application.properties`: `webhook.forward.url` (Standard `http://localhost:8081/applications`, per `MOCK_SERVICE_URL` änderbar), `webhook.forward.backoff=1s,2s,4s`, Timeouts.

Bestehende Datenbank um die Tabelle erweitern (im Repo-Wurzelordner, Daten bleiben erhalten):

```powershell
cmd /c "docker compose exec -T db psql -U <user> -d <datenbank> < db\migrations\001_webhook_event.sql"
```

## CORS

Ein Frontend im Browser (z. B. [frontend-vanilla](../frontend-vanilla/README.md) auf Port 5500) darf nur zugreifen, wenn sein Origin freigegeben ist: `cors.allowed-origins` in `application.properties` (Standard `http://localhost:5500,http://127.0.0.1:5500`, per `CORS_ALLOWED_ORIGINS` änderbar). Erlaubt sind `GET`, `POST`, `PUT`, `DELETE`; der `Location`-Header ist für JavaScript lesbar.

## Fehlerformat

Alle Fehler haben dasselbe Format:

```json
{
  "timestamp": "2026-12-02T10:15:30.123+01:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Die Anfrage ist ungültig.",
  "path": "/applications",
  "fieldErrors": [ { "field": "appliedAt", "message": "ist Pflicht, außer bei Status planned" } ]
}
```

| Status | Wann |
|---|---|
| 400 | Validierung fehlgeschlagen, ungültiges JSON, falscher Typ (`/companies/abc`), Verweis auf nicht vorhandene Stelle oder Kontakt, ungültiges Paging |
| 401 | Webhook ohne oder mit falschem Token |
| 404 | Ressource oder Pfad gibt es nicht |
| 405 | HTTP-Methode an diesem Pfad nicht erlaubt |
| 409 | Konflikt mit vorhandenen Daten: Firmenname doppelt, Firma mit Stellen oder Kontakten löschen |
| 500 | Unerwarteter Fehler (Details nur im Log, nicht in der Antwort) |

## Aufbau

```
src/main/java/de/stellenlotse/api/
├── ApiApplication.java
├── company/       Company, CompanyRequest, CompanyRepository, CompanyService, CompanyController
├── application/   Application, ApplicationRequest, ApplicationStatus, Datums-Validator, Repository, Service, Controller
├── job/           Job, JobSearchCriteria, JobRepository (dynamische Suche), JobController
├── lookup/        LookupController für Dropdown-Werte
├── webhook/       Empfang (Controller, Service), Weiterleitung mit Retry (WebhookForwarder, MockServiceClient)
├── common/        PageResponse und eigene Exceptions (404, 409, 400)
└── error/         ApiError und GlobalExceptionHandler (Fehlerformat an einer Stelle)
```

Schichten: **Controller** (HTTP, Validierung per `@Valid`) → **Service** (Geschäftsregeln, wirft eigene Exceptions) → **Repository** (SQL mit `JdbcClient`). Der `GlobalExceptionHandler` macht aus jeder Exception die passende Fehlerantwort.

## Designentscheidungen

- **`JdbcClient` statt JPA/Hibernate:** Das Schema existiert schon und wird von `job_search` und `reporting` mitbenutzt. Eigenes SQL macht sichtbar, was passiert, und das Framework legt keine Tabellen an (`spring.sql.init.mode=never`).
- **Prepared Statements auch bei der dynamischen Suche:** In den SQL-String kommen nur feste Bausteine, alle Eingaben gehen als benannte Parameter (`:query`) an die Datenbank. `%` und `_` in Suchbegriffen werden maskiert.
- **Validierung zweistufig:** Bean Validation prüft den Request (Pflichtfelder, Längen, Datumsregeln), der Service prüft Verweise (gibt es die Stelle, gehört der Kontakt zur Firma). Die CHECK-Constraints der Datenbank bleiben als letzte Absicherung.
- **409 statt Datenbankfehler beim Löschen:** Der Service zählt vorher Stellen und Kontakte und sagt, warum das Löschen nicht geht.
- **400 bei unbekannter `jobId` im Body:** Die angefragte URL existiert, nur der Inhalt ist falsch. 404 bleibt für „diese URL gibt es nicht“ reserviert.
- **Status klein im JSON** (`"applied"`), wie im ENUM der Datenbank. In Java folgt das Enum der Konvention (`APPLIED`).
- **Webhook zuerst speichern, dann weiterleiten:** Die Weiterleitung startet erst nach dem Commit (`@TransactionalEventListener(AFTER_COMMIT)`) und läuft asynchron (`@Async`). Der Absender bekommt sofort `202`, und es geht nie etwas nach außen, das in der Datenbank zurückgerollt wurde.
- **Idempotenz über die Datenbank:** `INSERT ... ON CONFLICT (event_id) DO NOTHING RETURNING id` erkennt Dubletten auch dann, wenn derselbe Webhook zweimal gleichzeitig ankommt.
- **Retry nur, wo er Sinn ergibt:** 5xx, 429 und Netzwerkfehler ja, andere 4xx nein. Exponentieller Backoff gibt einem überlasteten Dienst Zeit. Jeder Versuch wird mit Fehlertext gespeichert.
- **Token vor Body prüfen:** Ohne gültigen Token gibt es immer `401`, auch bei kaputtem JSON. Fremde erfahren nichts über das erwartete Format.
- **Tests mit denselben SQL-Dateien wie die echte Datenbank:** Vor jedem Integrationstest laufen `db/schema.sql` und `db/test_data.sql`. Ändert sich das Schema, merken es die Tests sofort.

## Tests

```powershell
.\mvnw.cmd test
```

| Art | Klassen | Braucht |
|---|---|---|
| Unit | `ApplicationDatesValidatorTest`, `ApplicationServiceTest`, `CompanyServiceTest`, `JobRepositoryTest`, `WebhookForwarderTest`, `WebhookTokenTest` | – |
| Integration | `CompanyApiIntegrationTest`, `ApplicationApiIntegrationTest`, `ManualApplicationIntegrationTest`, `JobApiIntegrationTest`, `LookupApiIntegrationTest`, `WebhookApiIntegrationTest`, `CorsIntegrationTest` | Docker |

Die Integrationstests starten mit Testcontainers ein eigenes PostgreSQL 18 und schicken Requests per MockMvc an die Controller. Die echte Datenbank wird dabei nicht benutzt. Für die Webhook-Tests läuft statt des Mock-Service ein kleiner HTTP-Server im Test (`StubMockService`), dem man Antworten vorgeben kann (z. B. „zweimal 503, dann 201“). 102 Tests insgesamt.
