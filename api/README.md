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
| PUT | `/applications/{id}` | Bewerbung ändern (z. B. Status) | 200 |
| DELETE | `/applications/{id}` | Bewerbung löschen | 204 |
| GET | `/jobs` | Stellen suchen, mit Filtern und Paging (siehe unten) | 200 |
| GET | `/jobs/{id}` | eine Stelle | 200 |
| GET | `/channels` | Kanäle für Dropdowns | 200 |
| GET | `/role-categories` | Rollenkategorien für Dropdowns | 200 |
| GET | `/application-statuses` | Status-Werte in Prozess-Reihenfolge | 200 |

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
- **Tests mit denselben SQL-Dateien wie die echte Datenbank:** Vor jedem Integrationstest laufen `db/schema.sql` und `db/test_data.sql`. Ändert sich das Schema, merken es die Tests sofort.

## Tests

```powershell
.\mvnw.cmd test
```

| Art | Klassen | Braucht |
|---|---|---|
| Unit | `ApplicationDatesValidatorTest`, `ApplicationServiceTest`, `CompanyServiceTest`, `JobRepositoryTest` | – |
| Integration | `CompanyApiIntegrationTest`, `ApplicationApiIntegrationTest`, `JobApiIntegrationTest`, `LookupApiIntegrationTest` | Docker |

Die Integrationstests starten mit Testcontainers ein eigenes PostgreSQL 18 und schicken Requests per MockMvc an die Controller. Die echte Datenbank wird dabei nicht benutzt.
