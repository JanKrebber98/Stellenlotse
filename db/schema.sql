DROP TABLE IF EXISTS webhook_event, application, contact, job, channel, role_category, company CASCADE;
DROP TYPE IF EXISTS application_status, forward_status;

CREATE TYPE application_status AS ENUM (
  'planned',
  'applied',
  'interview',
  'rejected',
  'offer'
);

CREATE TABLE company (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  address TEXT,
  website TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ
);

CREATE TABLE role_category (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ
);

CREATE TABLE channel (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ
);

CREATE TABLE job (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  company_id BIGINT NOT NULL REFERENCES company(id),
  channel_id BIGINT REFERENCES channel(id),
  role_category_id BIGINT REFERENCES role_category(id),
  title TEXT NOT NULL,
  description TEXT,
  location TEXT,
  url TEXT,
  reference_number TEXT UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ
);

CREATE TABLE contact (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  company_id BIGINT NOT NULL REFERENCES company(id),
  name TEXT NOT NULL,
  email TEXT,
  phone TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ
);

CREATE TABLE application (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  job_id BIGINT NOT NULL REFERENCES job(id),
  contact_id BIGINT REFERENCES contact(id),
  applied_at DATE,
  status application_status NOT NULL DEFAULT 'planned',
  response_at DATE,
  notes TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ,
  CONSTRAINT applied_requires_date
    CHECK (status = 'planned' OR applied_at IS NOT NULL),
  CONSTRAINT response_after_applied
    CHECK (response_at IS NULL OR (applied_at IS NOT NULL AND response_at >= applied_at))
);

CREATE INDEX ON job (channel_id);
CREATE INDEX ON job (company_id);
CREATE INDEX ON job (role_category_id);
CREATE INDEX ON contact (company_id);
CREATE INDEX ON application (job_id);
CREATE INDEX ON application (contact_id);

-- Empfangene Webhooks (Projekt 8). Jeder Webhook wird hier gespeichert, bevor er
-- verarbeitet und an den Mock-Service weitergeleitet wird.
CREATE TYPE forward_status AS ENUM (
  'pending',    -- Weiterleitung läuft noch
  'forwarded',  -- erfolgreich weitergeleitet
  'failed'      -- nach allen Versuchen gescheitert
);

CREATE TABLE webhook_event (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  -- Vom Absender vergebene id. UNIQUE macht den Empfang idempotent:
  -- Ein doppelt gesendeter Webhook wird erkannt und nicht noch einmal verarbeitet.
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

CREATE INDEX ON webhook_event (application_id);
