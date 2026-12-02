-- Migration für bestehende Datenbanken (Projekt 8): legt nur die neue Tabelle an.
-- Vorhandene Daten bleiben erhalten. Neue Datenbanken bekommen alles über schema.sql.
-- Kann mehrfach ausgeführt werden.

DO $$
BEGIN
  CREATE TYPE forward_status AS ENUM ('pending', 'forwarded', 'failed');
EXCEPTION
  WHEN duplicate_object THEN NULL;  -- Typ gibt es schon
END
$$;

CREATE TABLE IF NOT EXISTS webhook_event (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  event_id UUID NOT NULL UNIQUE,
  payload JSONB NOT NULL,
  application_id BIGINT REFERENCES application(id) ON DELETE SET NULL,
  forward_status forward_status NOT NULL DEFAULT 'pending',
  forward_attempts INTEGER NOT NULL DEFAULT 0,
  last_error TEXT,
  received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  forwarded_at TIMESTAMPTZ,
  CONSTRAINT forward_attempts_not_negative CHECK (forward_attempts >= 0)
);

CREATE INDEX IF NOT EXISTS webhook_event_application_id_idx ON webhook_event (application_id);
