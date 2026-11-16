DROP TABLE IF EXISTS application, contact, job, channel, role_category, company CASCADE;
DROP TYPE IF EXISTS application_status;

CREATE TYPE application_status AS ENUM (
  'planned',
  'applied',
  'interview',
  'rejected',
  'offer'
);

CREATE TABLE company (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL,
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
  channel_id BIGINT REFERENCES channel(id),
  contact_id BIGINT REFERENCES contact(id),
  applied_at DATE,
  status application_status NOT NULL DEFAULT 'planned',
  response_at DATE,
  notes TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ,
  CONSTRAINT applied_requires_date
    CHECK (status = 'planned' OR (applied_at IS NOT NULL AND channel_id IS NOT NULL)),
  CONSTRAINT response_after_applied
    CHECK (response_at IS NULL OR (applied_at IS NOT NULL AND response_at >= applied_at))
);

CREATE INDEX ON job (company_id);
CREATE INDEX ON job (role_category_id);
CREATE INDEX ON contact (company_id);
CREATE INDEX ON application (job_id);
CREATE INDEX ON application (channel_id);
CREATE INDEX ON application (contact_id);
