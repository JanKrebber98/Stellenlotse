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
