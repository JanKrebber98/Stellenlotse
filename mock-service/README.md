# mock-service – unzuverlässiger Dienst für Projekt 8

Kleiner HTTP-Server (nur Python-Standardbibliothek), an den die API empfangene Webhooks weiterleitet. Er beantwortet absichtlich einen Teil der Anfragen mit `503`, damit Retry und Backoff in der API sichtbar werden.

## Starten

Im Repo-Wurzelordner:

```powershell
docker compose up -d mock-service
```

Danach läuft er unter `http://localhost:8081`. Fehlerquote über `MOCK_FAILURE_RATE` in der `.env` (Standard `0.5` = jede zweite Anfrage scheitert, `0` = nie, `1` = immer).

## Endpunkte

| Methode | Pfad | Antwort |
|---|---|---|
| POST | `/applications` | `201` angenommen, `503` simulierter Fehler, `200` Wiederholung mit bekanntem `Idempotency-Key`, `400` ohne Key oder ohne JSON |
| GET | `/applications` | alle angenommenen Einträge |
| GET | `/health` | `200` mit eingestellter Fehlerquote |

Der Header `Idempotency-Key` (von der API = `eventId` des Webhooks) verhindert doppelte Einträge, falls eine Anfrage wiederholt wird, deren Antwort unterwegs verloren ging.

Log ansehen: `docker compose logs -f mock-service`
